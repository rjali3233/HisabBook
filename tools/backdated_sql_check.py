"""Backdated-entry SQL check. Runs the REAL schema (v1..v7) and the REAL SQL text, both extracted from the Kotlin
sources, against SQLite (Python sqlite3 - NOT through the app or Kotlin). Needs only python3 (3.9+ for zoneinfo).
Usage: python3 tools/backdated_sql_check.py        (from the project root)
Inserts that the DAOs do through ContentValues are repeated by hand in the helpers below, so they prove the schema,
triggers and queries - not the Kotlin DAO code itself."""
import re, sqlite3, sys, pathlib
from datetime import datetime, date, time, timedelta
from zoneinfo import ZoneInfo

ROOT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/java/com/hisabbook/app/data/db"

def triple(text):
    return [m.group(1).strip() for m in re.finditer(r'"""(.*?)"""', text, re.S)]

def ddl_from(path, start=None, stop=None):
    text = (ROOT / path).read_text()
    if start: text = text[text.index(start):]
    if stop: text = text[:text.index(stop)]
    out = []
    for m in re.finditer(r'"""(.*?)"""|^\s*"((?:CREATE|ALTER) [^"]*)"', text, re.S | re.M):
        out.append((m.group(1) or m.group(2)).strip())
    return out

def ledger_v5():
    text = (ROOT / "LedgerSchema.kt").read_text()
    text = text[text.index("object LedgerSchema"):text.index("object LedgerSql")]
    names = re.search(r'listOf\((.*?)\)\.joinToString', text, re.S).group(1)
    unchanged = " OR ".join(f"NEW.{f} IS NOT OLD.{f}" for f in re.findall(r'"(\w+)"', names))
    out = []
    for m in re.finditer(r'"""(.*?)"""|^\s*"((?:CREATE|ALTER) [^"]*)"', text, re.S | re.M):
        out.append((m.group(1) or m.group(2)).strip().replace("$SALE_FIELDS_UNCHANGED", unchanged))
    return out

def backdated_v7():
    text = (ROOT / "BackdatedSchema.kt").read_text()
    text = text[text.index("object BackdatedSchema"):text.index("object BackdatedSql")]
    names = re.search(r'listOf\((.*?)\)\.joinToString', text, re.S).group(1)
    unchanged = " OR ".join(f"NEW.{f} IS NOT OLD.{f}" for f in re.findall(r'"(\w+)"', names))
    return [s.replace("$SALE_FIELDS_UNCHANGED", unchanged) for s in triple(text)]

def consts(path, prefix=""):
    text = (ROOT / path).read_text()
    out = {prefix + m.group(1): m.group(2) for m in re.finditer(r'const val (\w+) =\s*"""(.*?)"""', text, re.S)}
    for m in re.finditer(r'const val (\w+) =\s*"([^"]*)"', text):
        out.setdefault(prefix + m.group(1), m.group(2))
    return out

Q = {}
Q.update(consts("ReportsSql.kt"))
Q.update(consts("LedgerSchema.kt", "LEDGER_"))
Q.update(consts("BackdatedSchema.kt", "BD_"))
CUSTOMER_LIST = re.search(r'val sqlText = """(.*?)"""', (ROOT / "CustomerDao.kt").read_text(), re.S).group(1)

V1_3 = ddl_from("HisabDatabase.kt", "SCHEMA_V1", "Migration(3, 4")
V4 = ddl_from("SalesSchema.kt", "object SalesSchema")
V5 = ledger_v5()
V6 = ddl_from("ReportsSchema.kt", "object ReportsSchema")
V7 = backdated_v7()

def q(name, rng=(0, 2**63 - 1), limit=100, offset=0):
    return (Q[name].replace("{FROM}", str(rng[0])).replace("{TO}", str(rng[1]))
            .replace("{LIMIT}", str(limit)).replace("{OFFSET}", str(offset)))

UNITS = [("kg", "Kilogram", "kg", "WEIGHT", 1000000), ("piece", "Piece", "pc", "COUNT", 1)]

def fresh(upto=7):
    db = sqlite3.connect(":memory:"); db.isolation_level = None
    db.execute("PRAGMA foreign_keys=ON")
    for s in V1_3 + V4 + V5: db.execute(s)
    for i, (code, name, sym, dim, base) in enumerate(UNITS):
        db.execute("INSERT INTO units(code,name,symbol,dimension,to_base,builtin,sort_order,created_at) VALUES(?,?,?,?,?,1,?,1)",
                   (code, name, sym, dim, base, i))
    for s in V6: db.execute(s)
    if upto >= 7:
        for s in V7: db.execute(s)
    return db

passed = 0
def check(name, cond, detail=""):
    global passed
    if not cond:
        print("FAIL:", name, detail); sys.exit(1)
    passed += 1; print("ok  ", name)

def refuses(db, sql, args=()):
    try: db.execute(sql, args)
    except sqlite3.DatabaseError: return True
    return False

ZONE = ZoneInfo("Asia/Karachi")
def ms(d, t=None, zone=ZONE):
    """Epoch millis of local day d (start of day) or d at time t."""
    dt = datetime.combine(d, t or time(0, 0), tzinfo=zone)
    return int(dt.timestamp() * 1000)

NOW_DT = datetime(2026, 12, 20, 15, 30, tzinfo=ZONE)
NOW = int(NOW_DT.timestamp() * 1000)

# ---- Python mirror of Backdating.resolve (Kotlin) used to produce the same values the DAO receives ----
def resolve(d, t=None, now=NOW, zone=ZONE):
    today = datetime.fromtimestamp(now / 1000, zone).date()
    if d is None: return "Missing"
    if d > today: return "InFuture"
    if d < date(2000, 1, 1): return "TooOld"
    if t is None:
        eff, known = (now, True) if d == today else (ms(d, None, zone), False)
    else:
        eff, known = ms(d, t, zone), True
        if eff > now: return "InFuture"
    return dict(effective=eff, timeKnown=known, historical=d < today, businessDate=d.isoformat(), tz=zone.key, enteredAt=now)

class Shop:
    def __init__(self, db):
        self.db = db; self.req = 0; self.bill = 0
    def rid(self):
        self.req += 1; return f"req-{self.req}"
    def customer(self, name):
        return self.db.execute("INSERT INTO customers(name,opening_balance_minor,archived,created_at,updated_at) VALUES(?,0,0,1,1)", (name,)).lastrowid
    def entry(self, cust, typ, amount, timing, note=None, memo=None, rid=None, sale_id=None):
        return self.db.execute(
            "INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,created_at,is_historical,time_known,tz_id,business_date,note,memo,request_id,sale_id) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
            (cust, typ, amount, timing["effective"], timing["enteredAt"], int(timing["historical"]), int(timing["timeKnown"]),
             timing["tz"], timing["businessDate"], note, memo, rid or self.rid(), sale_id)).lastrowid
    def previous(self, cust, amount, d, t=None, now=NOW, **kw):
        return self.entry(cust, "PREVIOUS", amount, resolve(d, t, now), **kw)
    def opening(self, cust, amount, d, now=NOW, **kw):
        return self.entry(cust, "OPENING", amount, resolve(d, None, now), **kw)
    def payment(self, cust, amount, d, t=None, now=NOW, **kw):
        return self.entry(cust, "PAYMENT", -amount, resolve(d, t, now), **kw)
    def sale(self, cust, total, paid, d, t=None, now=NOW):
        tm = resolve(d, t, now); self.bill += 1; rem = total - paid
        status = 'PAID' if rem == 0 else ('UNPAID' if paid == 0 else 'PARTIAL')
        sid = self.db.execute(
            "INSERT INTO sales(request_id,bill_number,customer_id,currency_code,sale_time,subtotal_minor,item_discount_minor,bill_discount_minor,total_minor,paid_minor,remaining_minor,status,created_at,is_historical,time_known,tz_id,business_date) VALUES(?,?,?,?,?,?,0,0,?,?,?,?,?,?,?,?,?)",
            (self.rid(), self.bill, cust, 'PKR', tm["effective"], total, total, paid, rem, status, now, int(tm["historical"]), int(tm["timeKnown"]), tm["tz"], tm["businessDate"])).lastrowid
        if cust and rem > 0:
            self.entry(cust, "SALE", rem, tm, sale_id=sid)
        return sid
    def reverse(self, entry_id, now=NOW):
        r = self.db.execute("SELECT customer_id, amount_minor, sale_id FROM customer_ledger WHERE id=?", (entry_id,)).fetchone()
        self.db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,created_at,reverses_id,note) VALUES(?,'REVERSAL',?,?,?,?,'mistake')",
                        (r[0], -r[1], now, now, entry_id))

def balance(db, cid): return db.execute("SELECT COALESCE(SUM(amount_minor),0) FROM customer_ledger WHERE customer_id=?", (cid,)).fetchone()[0]

def ledger(db, cid):
    """Rows of the REAL SELECT_LEDGER with running balances computed exactly like LedgerMath.withRunningBalance."""
    cur = db.execute(Q["LEDGER_SELECT_LEDGER"], (cid,)); cols = [c[0] for c in cur.description]
    out, run = [], 0
    for r in cur.fetchall():
        d = dict(zip(cols, r)); run += d["amount_minor"]; d["running"] = run; out.append(d)
    return out

D = lambda y, m, d: date(y, m, d)

# ============================================================ 1. v6 -> v7 upgrade keeps every old row
db = fresh(upto=6)
db.execute("INSERT INTO customers(name,opening_balance_minor,archived,created_at,updated_at) VALUES('Ali',10000,0,1,1)")
db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time) VALUES(1,'OPENING',10000,1000)")
db.execute("INSERT INTO sales(request_id,bill_number,customer_id,currency_code,sale_time,subtotal_minor,item_discount_minor,bill_discount_minor,total_minor,paid_minor,remaining_minor,status,created_at) VALUES('o1',1,1,'PKR',2000,4000,0,0,4000,0,4000,'UNPAID',2005)")
db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,sale_id) VALUES(1,'SALE',4000,2000,1)")
db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time) VALUES(1,'PAYMENT',-1000,3000)")
led_before = db.execute("SELECT id,customer_id,type,amount_minor,entry_time,note,sale_id,reverses_id,request_id FROM customer_ledger ORDER BY id").fetchall()
sales_before = db.execute("SELECT id,request_id,bill_number,sale_time,total_minor,status,created_at FROM sales").fetchall()
for s in V7: db.execute(s)
check("v6 database upgrades to v7 without touching ledger rows",
      led_before == db.execute("SELECT id,customer_id,type,amount_minor,entry_time,note,sale_id,reverses_id,request_id FROM customer_ledger ORDER BY id").fetchall())
check("v6 database upgrades to v7 without touching sales rows",
      sales_before == db.execute("SELECT id,request_id,bill_number,sale_time,total_minor,status,created_at FROM sales").fetchall())
check("old ledger rows: entered_at falls back to the old time column, not historical, time known",
      db.execute("SELECT entered_at, is_historical, time_known, created_at FROM v_ledger_effective WHERE id=1").fetchone() == (1000, 0, 1, None))
check("old customer balance unchanged after upgrade", balance(db, 1) == 13000)
check("both effective views were recreated and expose the new columns",
      all(c in [x[1] for x in db.execute("PRAGMA table_info(v_ledger_effective)")] for c in ("created_at", "business_date", "entered_at", "last_updated_at", "memo"))
      and "is_historical" in [x[1] for x in db.execute("PRAGMA table_info(v_sales_effective)")])
check("a fresh v7 database has the same objects as an upgraded one",
      sorted(r[0] for r in fresh(7).execute("SELECT name FROM sqlite_master WHERE type IN ('table','view','trigger','index')"))
      == sorted(r[0] for r in db.execute("SELECT name FROM sqlite_master WHERE type IN ('table','view','trigger','index')")))

# ============================================================ 2. previous udhaar
db = fresh(); sh = Shop(db); ali = sh.customer("Ali")
pid = sh.previous(ali, 250000, D(2026, 3, 5), note="Groceries on credit", memo="Eid shopping")
row = db.execute("SELECT type, amount_minor, entry_time, created_at, is_historical, time_known, business_date, tz_id, note, memo, sale_id FROM customer_ledger WHERE id=?", (pid,)).fetchone()
check("previous udhaar stores business moment = start of the chosen local day", row[2] == ms(D(2026, 3, 5)))
check("previous udhaar keeps the real entry timestamp separately", row[3] == NOW and row[3] != row[2])
check("previous udhaar is flagged historical, date-only, with its business date and zone",
      (row[4], row[5], row[6], row[7]) == (1, 0, "2026-03-05", "Asia/Karachi"))
check("previous udhaar keeps description and optional note, and has no bill", (row[8], row[9], row[10]) == ("Groceries on credit", "Eid shopping", None))
check("previous udhaar raises the balance by exactly its amount", balance(db, ali) == 250000)
check("previous udhaar creates no sale, sale item or stock movement",
      db.execute("SELECT (SELECT COUNT(*) FROM sales),(SELECT COUNT(*) FROM sale_items),(SELECT COUNT(*) FROM stock_movements)").fetchone() == (0, 0, 0))
check("previous udhaar is NOT sales revenue", db.execute(q("SALES_SUMMARY")).fetchone()[:2] == (0, 0))
check("previous udhaar counts as outstanding", db.execute(Q["OUTSTANDING_TOTALS"]).fetchone() == (1, 250000))
check("last udhaar date = the original udhaar date",
      db.execute(Q["CUSTOMER_LAST_DATES"], (ali,)).fetchone()[0] == ms(D(2026, 3, 5)))
tid = sh.previous(ali, 10000, D(2026, 3, 6), t=time(10, 30))
check("optional time: stored as that exact local moment and shown as a known time",
      db.execute("SELECT entry_time, time_known FROM customer_ledger WHERE id=?", (tid,)).fetchone() == (ms(D(2026, 3, 6), time(10, 30)), 1))
today_p = sh.previous(ali, 500, D(2026, 12, 20))
check("an entry for today without a time is a live entry (now), not historical",
      db.execute("SELECT entry_time, is_historical, time_known FROM customer_ledger WHERE id=?", (today_p,)).fetchone() == (NOW, 0, 1))

# ============================================================ 3. historical opening balance
db = fresh(); sh = Shop(db); bob = sh.customer("Bob")
sh.sale(bob, 30000, 0, D(2026, 6, 10))
op = sh.opening(bob, 120000, D(2026, 1, 1), note="Balance from the paper khata")
check("historical opening balance is a traceable OPENING ledger entry, not a sale",
      db.execute("SELECT type, business_date, is_historical, note FROM customer_ledger WHERE id=?", (op,)).fetchone() == ("OPENING", "2026-01-01", 1, "Balance from the paper khata"))
check("opening balance created no fake product sale", db.execute("SELECT COUNT(*) FROM sales").fetchone()[0] == 1 and db.execute("SELECT COUNT(*) FROM sale_items").fetchone()[0] == 0)
L = ledger(db, bob)
check("opening dated BEFORE an existing sale is placed first even though it was saved last",
      [r["type"] for r in L] == ["OPENING", "SALE"] and [r["running"] for r in L] == [120000, 150000])
check("opening balance does not make a customer 'last udhaar'", db.execute(Q["CUSTOMER_LAST_DATES"], (bob,)).fetchone()[0] == ms(D(2026, 6, 10)))
# same moment: opening always sorts first, whatever the id order
db = fresh(); sh = Shop(db); c2 = sh.customer("Cara")
sh.previous(c2, 5000, D(2026, 2, 2)); sh.opening(c2, 7000, D(2026, 2, 2))
check("on the same moment an opening balance sorts before other entries (tie rule)",
      [r["type"] for r in ledger(db, c2)] == ["OPENING", "PREVIOUS"])

# ============================================================ 4. backdated / historical payment
db = fresh(); sh = Shop(db); dan = sh.customer("Dan")
sale = sh.sale(dan, 100000, 0, D(2026, 11, 1))
pay = sh.payment(dan, 40000, D(2026, 11, 20), t=time(16, 45))
check("sale date and payment date stay separate",
      db.execute("SELECT sale_time FROM sales WHERE id=?", (sale,)).fetchone()[0] == ms(D(2026, 11, 1))
      and db.execute("SELECT entry_time FROM customer_ledger WHERE id=?", (pay,)).fetchone()[0] == ms(D(2026, 11, 20), time(16, 45)))
check("backdated payment keeps its real entry timestamp", db.execute("SELECT created_at FROM customer_ledger WHERE id=?", (pay,)).fetchone()[0] == NOW)
check("backdated payment lowers the balance by exactly its amount", balance(db, dan) == 60000)
check("last payment date is the payment's own date, last udhaar is the sale's",
      db.execute(Q["CUSTOMER_LAST_DATES"], (dan,)).fetchone() == (ms(D(2026, 11, 1)), ms(D(2026, 11, 20), time(16, 45))))
check("the bill itself is unchanged by a later payment", db.execute("SELECT remaining_minor, status FROM sales WHERE id=?", (sale,)).fetchone() == (100000, "UNPAID"))

# ============================================================ 5-6. totals and chronological ledger with running balances
db = fresh(); sh = Shop(db); eve = sh.customer("Eve")
sh.sale(eve, 50000, 0, D(2026, 12, 1), t=time(9, 0))          # saved first, dated Dec 1
sh.payment(eve, 20000, D(2026, 12, 10))                      # saved second, dated Dec 10
total_before = balance(db, eve)
sh.previous(eve, 80000, D(2026, 10, 15))                     # saved LAST, dated Oct 15
sh.payment(eve, 5000, D(2026, 12, 5), t=time(12, 0))         # saved after, dated Dec 5 (between)
L = ledger(db, eve)
check("ledger is in business-date order, not save order",
      [(r["type"], r["business_date"]) for r in L] == [("PREVIOUS", "2026-10-15"), ("SALE", "2026-12-01"), ("PAYMENT", "2026-12-05"), ("PAYMENT", "2026-12-10")])
check("running balances follow that order", [r["running"] for r in L] == [80000, 130000, 125000, 105000])
check("closing running balance equals the plain sum of all entries", L[-1]["running"] == balance(db, eve) == 105000)
check("total outstanding changed by exactly the two backdated amounts (80000 - 5000), not by their dates",
      balance(db, eve) == total_before + 80000 - 5000)
# Same entries, different dates -> same total
db2 = fresh(); s2 = Shop(db2); e2 = s2.customer("Eve2")
for amt, d_ in ((80000, D(2026, 12, 19)), (50000, D(2026, 1, 3))): s2.previous(e2, amt, d_)
db3 = fresh(); s3 = Shop(db3); e3 = s3.customer("Eve3")
for amt, d_ in ((80000, D(2026, 1, 3)), (50000, D(2026, 12, 19))): s3.previous(e3, amt, d_)
check("changing only the effective dates never changes the total", balance(db2, e2) == balance(db3, e3) == 130000)
check("customer list balance (real query) agrees with the ledger sum",
      db.execute(CUSTOMER_LIST.replace("$where", "c.archived = 0").replace("$having", "").replace("$order", "c.name"), []).fetchall()[0][9] == 105000)

# ============================================================ 7. historical report filtering
db = fresh(); sh = Shop(db); fay = sh.customer("Fay")
sh.sale(fay, 90000, 30000, D(2026, 12, 18))
sh.payment(fay, 10000, D(2026, 1, 15))                       # historical payment in January
sh.payment(fay, 7000, D(2026, 12, 19))
sh.previous(fay, 60000, D(2026, 1, 20))
jan = (ms(D(2026, 1, 1)), ms(D(2026, 2, 1))); dec = (ms(D(2026, 12, 1)), ms(D(2027, 1, 1)))
check("payments report: a January payment shows in January only", db.execute(q("PAYMENTS_SUMMARY", jan)).fetchone() == (1, 10000)
      and db.execute(q("PAYMENTS_SUMMARY", dec)).fetchone() == (1, 7000))
check("sales report: January has no sales although a udhaar was entered for January",
      db.execute(q("SALES_SUMMARY", jan)).fetchone()[:2] == (0, 0) and db.execute(q("SALES_SUMMARY", dec)).fetchone()[:2] == (1, 90000))
check("the entry date (today) is NOT what reports filter on: nothing is reported for the 20 Dec entry day",
      db.execute(q("PAYMENTS_SUMMARY", (ms(D(2026, 12, 20)), ms(D(2026, 12, 21))))).fetchone() == (0, 0))
tx = db.execute(q("TRANSACTIONS")).fetchall()
check("transaction list: previous udhaar appears as its own kind in business-date order",
      [r[0] for r in tx] == ["PAYMENT", "SALE", "PREVIOUS", "PAYMENT"], [r[0] for r in tx])
check("transaction count includes previous udhaar", db.execute(Q["TRANSACTION_COUNT"]).fetchone()[0] == 4)
cr = db.execute(q("CUSTOMER_REPORT", jan)).fetchall()
check("customer report for January counts the January payment but no credit sales", len(cr) == 1 and cr[0][5] == 0 and cr[0][6] == 10000)
check("top outstanding shows the previous udhaar date as last udhaar when it is the latest udhaar",
      db.execute(Q["TOP_OUTSTANDING"].replace("{LIMIT}", "5").replace("{OFFSET}", "0")).fetchone()[4] == ms(D(2026, 12, 18)))

# ============================================================ 8. duplicate submission prevention
db = fresh(); sh = Shop(db); gus = sh.customer("Gus")
req = "form-123"
sh.previous(gus, 9000, D(2026, 4, 4), rid=req)
check("same request id cannot store a second entry (double tap / retry)",
      refuses(db, "INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,created_at,request_id) VALUES(?,'PREVIOUS',9000,?,?,?)", (gus, ms(D(2026, 4, 4)), NOW, req)))
check("only one row exists after the duplicate attempt", db.execute("SELECT COUNT(*) FROM customer_ledger").fetchone()[0] == 1 and balance(db, gus) == 9000)
check("DAO idempotency query finds the stored entry", db.execute(Q["LEDGER_SELECT_ADJUSTMENT_BY_REQUEST"], (req,)).fetchone() is not None)
check("soft duplicate hint: same customer, type, amount and day is found",
      db.execute(Q["BD_FIND_SIMILAR"], (gus, "PREVIOUS", 9000, "2026-04-04")).fetchone() is not None
      and db.execute(Q["BD_FIND_SIMILAR"], (gus, "PREVIOUS", 9001, "2026-04-04")).fetchone() is None
      and db.execute(Q["BD_FIND_SIMILAR"], (gus, "PREVIOUS", 9000, "2026-04-05")).fetchone() is None)
first = db.execute("SELECT id FROM customer_ledger").fetchone()[0]; sh.reverse(first)
check("a reversed entry is no longer reported as similar", db.execute(Q["BD_FIND_SIMILAR"], (gus, "PREVIOUS", 9000, "2026-04-04")).fetchone() is None)
check("a failed duplicate insert inside a transaction leaves no partial row",
      (lambda: (db.execute("BEGIN"), db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,created_at,request_id) VALUES(?,'PREVIOUS',1,?,?,'x1')", (gus, 1, NOW)),
                refuses(db, "INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,created_at,request_id) VALUES(?,'PREVIOUS',1,?,?,'x1')", (gus, 1, NOW)), db.execute("ROLLBACK"))[2])()
      and db.execute("SELECT COUNT(*) FROM customer_ledger WHERE request_id='x1'").fetchone()[0] == 0)

# ============================================================ 9. validation inside SQLite
db = fresh(); sh = Shop(db); hal = sh.customer("Hal")
T = resolve(D(2026, 5, 5))
ins = "INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,created_at,sale_id) VALUES(?,?,?,?,?,?)"
check("previous udhaar with amount 0 is refused", refuses(db, ins, (hal, "PREVIOUS", 0, T["effective"], NOW, None)))
check("previous udhaar with a negative amount is refused", refuses(db, ins, (hal, "PREVIOUS", -5, T["effective"], NOW, None)))
check("opening balance with amount 0 is refused", refuses(db, ins, (hal, "OPENING", 0, T["effective"], NOW, None)))
check("a payment stored as a positive amount is refused", refuses(db, ins, (hal, "PAYMENT", 100, T["effective"], NOW, None)))
check("a business date later than the entry moment is refused", refuses(db, ins, (hal, "PREVIOUS", 100, NOW + 86_400_000, NOW, None)))
check("an invalid (zero / negative) date is refused", refuses(db, ins, (hal, "PREVIOUS", 100, 0, NOW, None)) and refuses(db, ins, (hal, "PREVIOUS", 100, -1, NOW, None)))
check("a previous udhaar cannot masquerade as a bill (sale_id)", refuses(db, ins, (hal, "PREVIOUS", 100, T["effective"], NOW, 1)))
check("a previous udhaar must carry its entry timestamp", refuses(db, ins, (hal, "PREVIOUS", 100, T["effective"], None, None)))
check("a bill dated in the future is refused",
      refuses(db, "INSERT INTO sales(request_id,bill_number,currency_code,sale_time,subtotal_minor,item_discount_minor,bill_discount_minor,total_minor,paid_minor,remaining_minor,status,created_at) VALUES('f',1,'PKR',?,10,0,0,10,10,0,'PAID',?)", (NOW + 1000, NOW)))
ok_id = sh.previous(hal, 100, D(2026, 5, 5))
check("ledger rows stay append-only (update refused)", refuses(db, "UPDATE customer_ledger SET amount_minor=1 WHERE id=?", (ok_id,)))
check("ledger rows stay append-only (delete refused)", refuses(db, "DELETE FROM customer_ledger WHERE id=?", (ok_id,)))
check("the new date columns cannot be edited either", refuses(db, "UPDATE customer_ledger SET business_date='2020-01-01' WHERE id=?", (ok_id,)))
s1 = sh.sale(hal, 1000, 0, D(2026, 5, 6))
check("bill business-date columns are immutable (guard trigger recreated)",
      refuses(db, "UPDATE sales SET is_historical=0 WHERE id=?", (s1,)) and refuses(db, "UPDATE sales SET business_date='2020-01-01' WHERE id=?", (s1,)))
check("a bill can still be reversed once (v5 behaviour kept)", not refuses(db, "UPDATE sales SET status='REVERSED' WHERE id=?", (s1,)))
check("entries written the old way (no new columns) are still accepted",
      not refuses(db, "INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time) VALUES(?,'ADJUSTMENT',50,?)", (hal, 5000)))

# ============================================================ 10. audit history
db = fresh(); sh = Shop(db); ian = sh.customer("Ian")
e = sh.previous(ian, 40000, D(2026, 2, 1))
r0 = db.execute("SELECT created_at, entered_at, last_updated_at FROM v_ledger_effective WHERE id=?", (e,)).fetchone()
check("a new entry's last-updated equals its entry timestamp", r0 == (NOW, NOW, NOW))
db.execute("INSERT INTO date_corrections(target_type,target_id,old_time,new_time,reason,corrected_at) VALUES('LEDGER',?,?,?,?,?)", (e, ms(D(2026, 2, 1)), ms(D(2026, 2, 3)), "typo", NOW + 5000))
r1 = db.execute("SELECT created_at, entry_time, effective_time, last_updated_at, business_date FROM v_ledger_effective WHERE id=?", (e,)).fetchone()
check("a date correction moves only the effective date and last-updated; entry timestamp and original date stay",
      r1 == (NOW, ms(D(2026, 2, 1)), ms(D(2026, 2, 3)), NOW + 5000, "2026-02-01"))
sh.reverse(e, now=NOW + 9000)
r2 = db.execute("SELECT reversed, last_updated_at FROM v_ledger_effective WHERE id=?", (e,)).fetchone()
check("reversing records last-updated, the original row stays", r2 == (1, NOW + 9000) and balance(db, ian) == 0)
check("history is kept: the original, the correction and the reversal are all still there",
      db.execute("SELECT COUNT(*) FROM customer_ledger").fetchone()[0] == 2 and db.execute("SELECT COUNT(*) FROM date_corrections").fetchone()[0] == 1)
prof = db.execute(Q["LEDGER_SELECT_PROFILE_TOTALS"], (ian,)).fetchone()
check("profile totals still work with previous udhaar (balance 0 after reversal)", prof[0] == 0)

# ============================================================ 11. time zones (reference model of Backdating.resolve)
r = resolve(D(2026, 1, 5), None, NOW, ZoneInfo("Asia/Karachi"))
check("Karachi: a date-only day starts at local midnight = 19:00 UTC the day before",
      datetime.fromtimestamp(r["effective"] / 1000, ZoneInfo("UTC")) == datetime(2026, 1, 4, 19, 0, tzinfo=ZoneInfo("UTC")))
ny = ZoneInfo("America/New_York"); now_ny = int(datetime(2026, 3, 9, 8, 0, tzinfo=ny).timestamp() * 1000)
r = resolve(D(2026, 3, 8), None, now_ny, ny)                  # US DST starts on 8 March 2026
check("DST day: start of day is the real local midnight and the stored business date is the chosen day",
      datetime.fromtimestamp(r["effective"] / 1000, ny).time() == time(0, 0) and r["businessDate"] == "2026-03-08")
check("business_date text is independent of the zone the phone is in later",
      datetime.fromtimestamp(ms(D(2026, 1, 5)) / 1000, ZoneInfo("America/Los_Angeles")).date().isoformat() != "2026-01-05" and resolve(D(2026, 1, 5))["businessDate"] == "2026-01-05")
check("future day rejected", resolve(D(2026, 12, 21)) == "InFuture")
check("future time today rejected", resolve(D(2026, 12, 20), time(18, 0)) == "InFuture")
check("past time today accepted and not historical",
      (lambda x: x["historical"] is False and x["timeKnown"])(resolve(D(2026, 12, 20), time(9, 0))))
check("too-old date rejected", resolve(D(1999, 12, 31)) == "TooOld")
check("missing date rejected", resolve(None) == "Missing")
check("a Karachi payment at 23:30 on 19 Dec is still in the 19 Dec report, not 20 Dec",
      (lambda: (lambda db_: (lambda s_: (s_.payment(s_.customer("Zed"), 100, D(2026, 12, 19), t=time(23, 30)),
                db_.execute(q("PAYMENTS_SUMMARY", (ms(D(2026, 12, 19)), ms(D(2026, 12, 20))))).fetchone())[1])(Shop(db_)))(fresh()))() == (1, 100))

print(f"\nALL {passed} CHECKS PASSED")
