"""Stage 10 SQL check. Runs the REAL schema (v1..v6) and the REAL report SQL text, both extracted from the Kotlin
sources, against SQLite (Python sqlite3 - not through the app). Needs only python3.
Usage: python3 tools/reports_sql_check.py        (from the project root)
Inserts that the DAOs do through ContentValues are repeated by hand in the helpers below."""
import re, sqlite3, sys, pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/java/com/hisabbook/app/data/db"

def ddl_from(path, start=None, stop=None):
    text = (ROOT / path).read_text()
    if start: text = text[text.index(start):]
    if stop: text = text[:text.index(stop)]
    out = []
    for m in re.finditer(r'"""(.*?)"""|^\s*"((?:CREATE|ALTER) [^"]*)"', text, re.S | re.M):
        out.append((m.group(1) or m.group(2)).strip())
    return out

def ledger_schema():
    text = (ROOT / "LedgerSchema.kt").read_text()
    text = text[text.index("object LedgerSchema"):text.index("object LedgerSql")]
    names = re.search(r'listOf\((.*?)\)\.joinToString', text, re.S).group(1)
    fields = re.findall(r'"(\w+)"', names)
    unchanged = " OR ".join(f"NEW.{f} IS NOT OLD.{f}" for f in fields)
    stmts = []
    for m in re.finditer(r'"""(.*?)"""|^\s*"((?:CREATE|ALTER) [^"]*)"', text, re.S | re.M):
        stmts.append((m.group(1) or m.group(2)).strip().replace("$SALE_FIELDS_UNCHANGED", unchanged))
    return stmts

def sql_constants():
    text = (ROOT / "ReportsSql.kt").read_text()
    q = {}
    for m in re.finditer(r'const val (\w+) =\s*"""(.*?)"""', text, re.S):
        q[m.group(1)] = m.group(2)
    for m in re.finditer(r'const val (\w+) =\s*"([^"]*)"', text):
        q.setdefault(m.group(1), m.group(2))
    return q

Q = sql_constants()
_led = (ROOT / "LedgerSchema.kt").read_text()
_led = _led[_led.index("object LedgerSql"):]
for _m in re.finditer(r'const val (\w+) =\s*"""(.*?)"""', _led, re.S): Q["LEDGER_" + _m.group(1)] = _m.group(2)
_cd = (ROOT / "CustomerDao.kt").read_text()
BILL_SUMMARY = re.search(r'const val SELECT_SUMMARY =\s*"""(.*?)"""', (ROOT / "BillDao.kt").read_text(), re.S).group(1)
CUSTOMER_LIST = re.search(r'val sqlText = """(.*?)"""', _cd, re.S).group(1)
V1_3 = ddl_from("HisabDatabase.kt", "SCHEMA_V1", "Migration(3, 4")
V4 = ddl_from("SalesSchema.kt", "object SalesSchema")
V5 = ledger_schema()
V6 = ddl_from("ReportsSchema.kt", "object ReportsSchema")

def backdated_v7():
    """v7 (backdated entry): the real statements from BackdatedSchema.kt. Report SQL now reads the v7 columns."""
    text = (ROOT / "BackdatedSchema.kt").read_text()
    text = text[text.index("object BackdatedSchema"):text.index("object BackdatedSql")]
    names = re.search(r'listOf\((.*?)\)\.joinToString', text, re.S).group(1)
    unchanged = " OR ".join(f"NEW.{f} IS NOT OLD.{f}" for f in re.findall(r'"(\w+)"', names))
    return [m.group(1).strip().replace("$SALE_FIELDS_UNCHANGED", unchanged) for m in re.finditer(r'"""(.*?)"""', text, re.S)]
V7 = backdated_v7()

def q(name, rng=(0, 2**63 - 1), limit=100, offset=0):
    return (Q[name].replace("{FROM}", str(rng[0])).replace("{TO}", str(rng[1]))
            .replace("{LIMIT}", str(limit)).replace("{OFFSET}", str(offset)))

UNITS = [("kg", "Kilogram", "kg", "WEIGHT", 1000000), ("g", "Gram", "g", "WEIGHT", 1000),
         ("piece", "Piece", "pc", "COUNT", 1), ("packet", "Packet", "pkt", "OTHER", 1)]

def fresh(upto=7):
    db = sqlite3.connect(":memory:"); db.isolation_level = None
    db.execute("PRAGMA foreign_keys=ON")
    for s in V1_3 + V4: db.execute(s)
    if upto >= 5:
        for s in V5: db.execute(s)
    for i, (code, name, sym, dim, base) in enumerate(UNITS):
        db.execute("INSERT INTO units(code,name,symbol,dimension,to_base,builtin,sort_order,created_at) VALUES(?,?,?,?,?,1,?,1)",
                   (code, name, sym, dim, base, i))
    if upto >= 6:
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

def uid(db, code): return db.execute("SELECT id FROM units WHERE code=?", (code,)).fetchone()[0]

DAY = 86_400_000
D0 = 20_000 * DAY            # an arbitrary UTC midnight; "day N" below = D0 + N*DAY

class Shop:
    def __init__(self, db):
        self.db = db; self.bill = 0; self.req = 0
        db.execute("INSERT INTO products(name,unit_id,selling_price_minor,purchase_price_minor,track_stock,created_at,updated_at) VALUES('Rice',?,17000,12000,1,1,1)", (uid(db, 'kg'),))
        db.execute("INSERT INTO products(name,unit_id,selling_price_minor,track_stock,created_at,updated_at) VALUES('Soap',?,5000,0,1,1)", (uid(db, 'piece'),))
        db.execute("INSERT INTO products(name,unit_id,selling_price_minor,purchase_price_minor,track_stock,created_at,updated_at) VALUES('Tea',?,90000,1,0,1,1)", (uid(db, 'packet'),))
    def customer(self, name, phone=None, opening=0, archived=0):
        cid = self.db.execute("INSERT INTO customers(name,phone,opening_balance_minor,archived,created_at,updated_at) VALUES(?,?,?,?,1,1)", (name, phone, opening, archived)).lastrowid
        if opening: self.db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time) VALUES(?,'OPENING',?,1)", (cid, opening))
        return cid
    def sale(self, cust, t, total, paid, items=None, disc=0):
        """items: list of (product_id, qty_milli, unit_code, net, cost_or_None)"""
        self.bill += 1; self.req += 1
        rem = total - paid
        status = 'PAID' if rem == 0 else ('UNPAID' if paid == 0 else 'PARTIAL')
        sid = self.db.execute("INSERT INTO sales(request_id,bill_number,customer_id,currency_code,sale_time,subtotal_minor,item_discount_minor,bill_discount_minor,total_minor,paid_minor,remaining_minor,status,created_at) VALUES(?,?,?,?,?,?,0,?,?,?,?,?,?)",
            (f"r{self.req}", self.bill, cust, 'PKR', t, total + disc, disc, total, paid, rem, status, t + 5)).lastrowid
        for n, (pid, qty, ucode, net, cost) in enumerate(items or [(1, 1000, 'kg', total, 12000)], 1):
            u = uid(self.db, ucode)
            self.db.execute("INSERT INTO sale_items(sale_id,line_no,product_id,product_name,rate_minor,catalog_rate_minor,rate_unit_id,rate_unit_name,rate_unit_symbol,qty_milli,qty_unit_id,qty_unit_name,qty_unit_symbol,gross_minor,discount_minor,net_minor,purchase_price_minor,cost_minor) VALUES(?,?,?,(SELECT name FROM products WHERE id=?),1,1,?,'x','x',?,?,'x','x',?,0,?,NULL,?)",
                (sid, n, pid, pid, u, qty, u, net, net, cost))
        if cust and rem > 0:
            self.db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,sale_id) VALUES(?,'SALE',?,?,?)", (cust, rem, t, sid))
        return sid
    def payment(self, cust, t, amount):
        return self.db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time) VALUES(?,'PAYMENT',?,?)", (cust, -amount, t)).lastrowid
    def adjust(self, cust, t, amount):
        return self.db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,note) VALUES(?,'ADJUSTMENT',?,?,'fix')", (cust, amount, t)).lastrowid
    def reverse_payment(self, entry_id, t):
        r = self.db.execute("SELECT customer_id, amount_minor FROM customer_ledger WHERE id=?", (entry_id,)).fetchone()
        self.db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,reverses_id) VALUES(?,'REVERSAL',?,?,?)", (r[0], -r[1], t, entry_id))
    def reverse_sale(self, sid, t):
        r = self.db.execute("SELECT customer_id FROM sales WHERE id=?", (sid,)).fetchone()
        l = self.db.execute("SELECT id, amount_minor FROM customer_ledger WHERE sale_id=? AND type='SALE'", (sid,)).fetchone()
        if l: self.db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,sale_id,reverses_id) VALUES(?,'REVERSAL',?,?,?,?)", (r[0], -l[1], t, sid, l[0]))
        self.db.execute("UPDATE sales SET status='REVERSED' WHERE id=?", (sid,))
    def correct(self, target, tid, new_time, reason="wrong day", now=999):
        view = "v_sales_effective" if target == 'SALE' else "v_ledger_effective"
        old = self.db.execute(f"SELECT effective_time FROM {view} WHERE id=?", (tid,)).fetchone()[0]
        self.db.execute("INSERT INTO date_corrections(target_type,target_id,old_time,new_time,reason,corrected_at) VALUES(?,?,?,?,?,?)", (target, tid, old, new_time, reason, now))

def one(db, sql): return db.execute(sql).fetchone()
def rows(db, sql): return db.execute(sql).fetchall()
def day(n, h=12, m=0, s=0, ms=0): return D0 + n * DAY + ((h * 60 + m) * 60 + s) * 1000 + ms

# ------------------------------------------------------------------ 1. schema + upgrade keeps data
db = fresh(upto=5)
sh = Shop(db)
ali = sh.customer("Ali", "+923001", opening=10000)
s_old = sh.sale(ali, day(1), 4000, 0)
sh.payment(ali, day(2), 1000)
before = rows(db, "SELECT id, customer_id, type, amount_minor, entry_time FROM customer_ledger ORDER BY id")
SALES_COLS = "id,request_id,bill_number,customer_id,currency_code,sale_time,subtotal_minor,item_discount_minor,bill_discount_minor,total_minor,paid_minor,remaining_minor,status,note,created_at"  # the pre-v7 columns: v7 only ADDS columns
sales_before = rows(db, f"SELECT {SALES_COLS} FROM sales")
for s in V6 + V7: db.execute(s)
check("v5 database upgrades to v6 without touching ledger rows",
      before == rows(db, "SELECT id, customer_id, type, amount_minor, entry_time FROM customer_ledger ORDER BY id"))
check("v5 database upgrades to v6 without touching sales rows", sales_before == rows(db, f"SELECT {SALES_COLS} FROM sales"))
check("views exist after upgrade", len(rows(db, "SELECT name FROM sqlite_master WHERE type='view' AND name LIKE 'v_%'")) == 2)
check("uncorrected effective time equals original sale_time",
      one(db, "SELECT effective_time = sale_time FROM v_sales_effective") == (1,))
check("uncorrected ledger effective time equals entry_time",
      one(db, "SELECT SUM(effective_time != entry_time) FROM v_ledger_effective") == (0,))
check("fresh install (all steps) builds the same objects",
      sorted(r[0] for r in rows(fresh(), "SELECT name FROM sqlite_master WHERE name NOT LIKE 'sqlite_%'")) ==
      sorted(r[0] for r in rows(db, "SELECT name FROM sqlite_master WHERE name NOT LIKE 'sqlite_%'")))

# ------------------------------------------------------------------ 2. fixture
db = fresh(); sh = Shop(db)
ali = sh.customer("Ali", "+923001", opening=10000)       # owes 100.00 from before
bina = sh.customer("Bina", "+923002")
cara = sh.customer("Cara", None)                          # never buys: zero balance
dan = sh.customer("Dan", "+923004", opening=500, archived=1)   # archived but still owes
RICE, SOAP, TEA = 1, 2, 3
d_today, d_yest = 10, 9
cash1  = sh.sale(None, day(d_today, 9), 1000, 1000, [(RICE, 1000, 'kg', 1000, 700)])             # cash bill
credit = sh.sale(ali, day(d_today, 10), 5000, 0, [(RICE, 2500, 'kg', 3000, 2000), (SOAP, 4000, 'piece', 2000, None)], disc=0)
part   = sh.sale(bina, day(d_today, 11), 3000, 1000, [(RICE, 500, 'g', 3000, 150)], disc=200)    # part payment at the counter
pay_a  = sh.payment(ali, day(d_today, 12), 2000)
pay_b  = sh.payment(bina, day(d_today, 13), 500)
sh.reverse_payment(pay_b, day(d_today, 14))
junk   = sh.sale(bina, day(d_today, 15), 9999, 0, [(RICE, 100000, 'kg', 9999, 1)])
sh.reverse_sale(junk, day(d_today, 16))
yest   = sh.sale(None, day(d_yest, 23, 59, 59, 999), 800, 800, [(SOAP, 2000, 'piece', 800, 400)])  # last ms of yesterday
midnight = sh.sale(None, day(d_today, 0, 0, 0, 0), 200, 200, [(SOAP, 1000, 'piece', 200, 100)])    # first ms of today
sh.adjust(bina, day(d_today, 17), 100)
today = (day(d_today, 0), day(d_today + 1, 0)); yesterday = (day(d_yest, 0), day(d_today, 0))

# ------------------------------------------------------------------ 3. sales summary
n, total, cash, cr, disc, gross = one(db, q("SALES_SUMMARY", today))
check("today: bills counted without the reversed bill", n == 4, n)
check("today: total sales = cash+credit bills only", total == 1000 + 5000 + 3000 + 200, total)
check("today: cash sales = amounts paid at the counter", cash == 1000 + 0 + 1000 + 200, cash)
check("today: credit sales = remaining amounts", cr == 0 + 5000 + 2000 + 0, cr)
check("today: cash + credit = total (credit sales not counted twice)", cash + cr == total)
check("today: discounts are summed", disc == 200 and gross == total + 200, (disc, gross))
check("today: payments received are NOT part of sales", total == 9200)
check("reversed bill is reported separately", one(db, q("REVERSED_SALES", today)) == (1, 9999))
n_y, total_y, *_ = one(db, q("SALES_SUMMARY", yesterday))
check("yesterday: last millisecond before midnight is yesterday's", (n_y, total_y) == (1, 800))
check("a bill at exactly 00:00:00.000 belongs to the new day", (day(d_today, 0) in [r[0] for r in rows(db, q("SALES_POINTS", today))]))
check("range end is exclusive", one(db, q("SALES_SUMMARY", (day(d_today, 0), day(d_today, 0) + 1)))[0] == 1)
check("empty range gives zeros", one(db, q("SALES_SUMMARY", (day(50, 0), day(51, 0)))) == (0, 0, 0, 0, 0, 0))
n_all, total_all, *_ = one(db, q("SALES_SUMMARY"))
check("whole period adds yesterday and today", (n_all, total_all) == (5, 9200 + 800))

# ------------------------------------------------------------------ 4. payments
check("payments today: reversed payment excluded", one(db, q("PAYMENTS_SUMMARY", today)) == (1, 2000))
check("empty payments range", one(db, q("PAYMENTS_SUMMARY", (day(50, 0), day(51, 0)))) == (0, 0))
check("payment points are positive amounts", rows(db, q("PAYMENT_POINTS", today)) == [(day(d_today, 12), 2000)])

# ------------------------------------------------------------------ 5. outstanding
# Ali: 10000 + 5000 - 2000 = 13000; Bina: 2000 - 500 + 500 (reversal) + 9999-9999 + 100 = 2100; Dan 500; Cara 0
check("outstanding totals use the ledger (payments and reversals subtracted)", one(db, Q["OUTSTANDING_TOTALS"]) == (3, 13000 + 2100 + 500), one(db, Q["OUTSTANDING_TOTALS"]))
check("zero-balance counts active customers only", one(db, Q["ZERO_BALANCE_CUSTOMERS"]) == (1,))
check("active customer count excludes archived", one(db, Q["ACTIVE_CUSTOMER_COUNT"]) == (3,))
top = rows(db, q("TOP_OUTSTANDING", limit=5))
check("top outstanding sorted highest first", [(r[1], r[3]) for r in top] == [("Ali", 13000), ("Bina", 2100), ("Dan", 500)], top)
check("top outstanding only positive balances", all(r[3] > 0 for r in top))
check("last udhaar of Ali is the credit sale, not the later payment", top[0][4] == day(d_today, 10), top[0])
check("customer with only an opening balance has no udhaar date", top[2][4] is None, top[2])
check("last udhaar ignores the reversed credit bill", top[1][4] == day(d_today, 11), top[1])

# ------------------------------------------------------------------ 6. customer report
cust = {r[1]: r for r in rows(db, q("CUSTOMER_REPORT", today))}
check("customer report only lists active-in-range customers", set(cust) == {"Ali", "Bina"}, set(cust))
a = cust["Ali"]
check("Ali: credit sales / payments / balance", (a[5], a[6], a[4]) == (5000, 2000, 13000), a)
check("Ali: transaction count", a[7] == 2)
check("Ali: last udhaar and last payment are separate dates", (a[8], a[9]) == (day(d_today, 10), day(d_today, 12)), a)
b = cust["Bina"]
check("Bina: reversed credit sale and reversed payment are excluded", (b[5], b[6], b[7]) == (2000, 0, 1), b)
check("customer report follows the range", rows(db, q("CUSTOMER_REPORT", (day(50, 0), day(51, 0)))) == [])
check("customer report balance ignores the range", cust["Ali"][4] == 13000)

# ------------------------------------------------------------------ 7. product report and profit
prod = rows(db, q("PRODUCT_SALES", today))
by = {(r[1], r[5]): r for r in prod}   # (name, unit symbol)
check("product rows are per unit (kg and g of Rice stay separate rows)", ("Rice", "kg") in by and ("Rice", "g") in by, list(by))
check("kg and piece/other units never merged", ("Soap", "pc") in by and by[("Soap", "pc")][11] == 5000)
check("rice kg quantity and net", (by[("Rice", "kg")][11], by[("Rice", "kg")][12]) == (1000 + 2500, 1000 + 3000))
check("reversed bill lines are not counted", by[("Rice", "kg")][11] != 1000 + 2500 + 100000)
check("soap lines: one has no cost, so cost is incomplete", (by[("Soap", "pc")][14], by[("Soap", "pc")][15]) == (2, 1), by[("Soap", "pc")])
check("rice kg: every line costed", by[("Rice", "kg")][14] == by[("Rice", "kg")][15] == 2)
lines, costed, cost = one(db, q("COST_COVERAGE", today))
check("cost coverage detects missing purchase cost", (lines, costed) == (5, 4), (lines, costed, cost))
check("recorded cost is summed only over costed lines", cost == 700 + 2000 + 150 + 100, cost)
check("whole-bill discount is already inside sales.total (net revenue)", one(db, q("SALES_SUMMARY", today))[1] == 9200)
check("product ordering: best seller first", prod[0][12] >= prod[-1][12])

# ------------------------------------------------------------------ 8. transactions list
tx = rows(db, q("TRANSACTIONS", limit=100))
times = [r[4] for r in tx]
check("transactions newest first", times == sorted(times, reverse=True), times)
check("transaction kinds present", {r[0] for r in tx} == {"SALE", "PAYMENT", "ADJUSTMENT"})
check("reversed bill and reversed payment stay visible as REVERSED",
      {(r[0], r[6]) for r in tx if r[6] == 'REVERSED'} == {("SALE", "REVERSED"), ("PAYMENT", "REVERSED")})
check("payment rows show positive amounts", [r[5] for r in tx if r[0] == 'PAYMENT'] == [500, 2000][::-1] or sorted(r[5] for r in tx if r[0] == 'PAYMENT') == [500, 2000])
page1 = rows(db, q("TRANSACTIONS", limit=3, offset=0)); page2 = rows(db, q("TRANSACTIONS", limit=3, offset=3))
check("pagination is stable and non-overlapping", page1 + page2 == tx[:6])
check("transaction count matches", one(db, Q["TRANSACTION_COUNT"])[0] == len(tx))

# ------------------------------------------------------------------ 9. last dates for one customer
ld = db.execute(Q["CUSTOMER_LAST_DATES"], (ali,)).fetchone()
check("customer last dates: udhaar and payment", ld == (day(d_today, 10), day(d_today, 12)), ld)
sh.payment(ali, day(d_today + 3), 100)
check("a later payment does not change last udhaar", db.execute(Q["CUSTOMER_LAST_DATES"], (ali,)).fetchone()[0] == day(d_today, 10))
check("a later payment moves last payment", db.execute(Q["CUSTOMER_LAST_DATES"], (ali,)).fetchone()[1] == day(d_today + 3))
check("customer with no credit sale has no udhaar date", db.execute(Q["CUSTOMER_LAST_DATES"], (cara,)).fetchone() == (None, None))
sh.sale(ali, day(d_today + 5, 8), 700, 0)
sh.sale(ali, day(d_today + 4, 8), 300, 0)   # older sale entered later
check("multiple sales: last udhaar is the latest sale DATE, not the latest entry", db.execute(Q["CUSTOMER_LAST_DATES"], (ali,)).fetchone()[0] == day(d_today + 5, 8))

# ------------------------------------------------------------------ 10. date correction
sale_row_before = one(db, f"SELECT sale_time, created_at, total_minor, paid_minor, remaining_minor FROM sales WHERE id={credit}")
bal_before = one(db, f"SELECT SUM(amount_minor) FROM customer_ledger WHERE customer_id={ali}")[0]
today_before = one(db, q("SALES_SUMMARY", today)); yest_before = one(db, q("SALES_SUMMARY", yesterday))
sh.correct('SALE', credit, day(d_yest, 10), reason="entered a day late")
check("correction moves the bill out of today", one(db, q("SALES_SUMMARY", today))[1] == today_before[1] - 5000)
check("correction moves the bill into yesterday", one(db, q("SALES_SUMMARY", yesterday))[1] == yest_before[1] + 5000)
check("original sale_time, created_at and amounts are untouched",
      one(db, f"SELECT sale_time, created_at, total_minor, paid_minor, remaining_minor FROM sales WHERE id={credit}") == sale_row_before)
check("customer balance is unchanged by a date correction", one(db, f"SELECT SUM(amount_minor) FROM customer_ledger WHERE customer_id={ali}")[0] == bal_before)
check("the credit-sale ledger row follows the bill's effective date", one(db, f"SELECT effective_time FROM v_ledger_effective WHERE sale_id={credit} AND type='SALE'") == (day(d_yest, 10),))
check("old and new date are recorded", one(db, f"SELECT old_time, new_time, reason, corrected_at FROM date_corrections WHERE target_id={credit}") == (day(d_today, 10), day(d_yest, 10), "entered a day late", 999))
check("product report follows the correction", {r[1] for r in rows(db, q("PRODUCT_SALES", yesterday))} >= {"Rice", "Soap"})
cust2 = {r[1]: r for r in rows(db, q("CUSTOMER_REPORT", yesterday))}
check("customer report follows the correction", cust2.get("Ali", [0]*10)[5] == 5000)
sh.correct('SALE', credit, day(d_today, 10), reason="changed my mind")
check("a second correction wins; history keeps both rows", one(db, "SELECT COUNT(*) FROM date_corrections")[0] == 2 and
      one(db, q("SALES_SUMMARY", today))[1] == today_before[1])
check("the second correction records the previous EFFECTIVE date as old", one(db, f"SELECT old_time FROM date_corrections WHERE target_id={credit} ORDER BY id DESC LIMIT 1") == (day(d_yest, 10),))
sh.correct('LEDGER', pay_a, day(d_today + 1, 9), reason="late entry")
check("a payment can be re-dated on its own", one(db, q("PAYMENTS_SUMMARY", today))[1] == 0 and one(db, q("PAYMENTS_SUMMARY", (day(d_today + 1, 0), day(d_today + 2, 0))))[1] == 2000)
check("payment re-dating does not change last udhaar", db.execute(Q["CUSTOMER_LAST_DATES"], (ali,)).fetchone()[0] == day(d_today + 5, 8))
def raises(sql, args=()):
    try: db.execute(sql, args); return False
    except sqlite3.Error: return True
check("date_corrections rows cannot be updated", raises("UPDATE date_corrections SET new_time = 5"))
check("date_corrections rows cannot be deleted", raises("DELETE FROM date_corrections"))
check("a sale's own time still cannot be edited (v5 trigger)", raises("UPDATE sales SET sale_time = 5 WHERE id = ?", (credit,)))
check("ledger rows still cannot be edited", raises("UPDATE customer_ledger SET entry_time = 5 WHERE id = ?", (pay_a,)))
check("a no-op correction is rejected", raises("INSERT INTO date_corrections(target_type,target_id,old_time,new_time,corrected_at) VALUES('SALE',1,5,5,1)"))
check("unknown target type rejected", raises("INSERT INTO date_corrections(target_type,target_id,old_time,new_time,corrected_at) VALUES('X',1,5,6,1)"))
check("correction lookups return type/time for the DAO", db.execute(Q["LEDGER_FOR_CORRECTION"], (pay_a,)).fetchone() == ("PAYMENT", day(d_today + 1, 9), 0))
check("sale lookup for the DAO", db.execute(Q["SALE_FOR_CORRECTION"], (credit,)).fetchone() == ("UNPAID", day(d_today, 10)))
check("reversed bill is visible to the DAO as REVERSED", db.execute(Q["SALE_FOR_CORRECTION"], (junk,)).fetchone()[0] == "REVERSED")

# ------------------------------------------------------------------ 10b. changed Stage 3/7 queries use effective dates
led = db.execute(Q["LEDGER_SELECT_LEDGER"], (ali,)).fetchall()
check("statement query: rows are ordered by EFFECTIVE date", [r[4] for r in led] == sorted(r[4] for r in led), [r[4] for r in led])
pay_row = [r for r in led if r[0] == pay_a][0]
check("statement query: re-dated payment shows its corrected date", pay_row[4] == day(d_today + 1, 9), pay_row)
check("statement query: reversed flag is present", all(r[9] in (0, 1) for r in led))
check("statement amounts equal the stored amounts (a date correction never changes money)",
      {r[0]: r[3] for r in led} == dict(db.execute(f"SELECT id, amount_minor FROM customer_ledger WHERE customer_id={ali}").fetchall()))
prof = db.execute(Q["LEDGER_SELECT_PROFILE_TOTALS"], (ali,)).fetchone()
check("profile totals: last transaction uses effective dates", prof[4] == max(r[4] for r in led if r[2] != 'OPENING'), prof)
check("profile totals: balance unchanged", prof[0] == sum(r[3] for r in led))
check("profile totals work for a customer with no rows", db.execute(Q["LEDGER_SELECT_PROFILE_TOTALS"], (cara,)).fetchone()[0] == 0)
lst = db.execute(CUSTOMER_LIST.replace("$where", "c.archived = 0").replace("$having", "").replace("$order", "balance DESC, c.name COLLATE NOCASE ASC")).fetchall()
names = {r[1]: r for r in lst}
check("customer list: balance comes from the full ledger", names["Ali"][9] == 10000 + 5000 - 2000 - 100 + 700 + 300, names["Ali"][9])
check("customer list: last udhaar of Ali = latest credit sale date", names["Ali"][-1] == day(d_today + 5, 8), names["Ali"][-1])
check("customer list: customer without credit sale has NULL last udhaar", names["Cara"][-1] is None)
check("customer list: a payment-only customer would show no udhaar", names["Cara"][-2] == 0)
check("customer list: archived customers excluded by the where clause", "Dan" not in names)

bill = db.execute(BILL_SUMMARY + " WHERE s.id = ?", (credit,)).fetchone()
cols = [d[0] for d in db.execute(BILL_SUMMARY + " WHERE s.id = ?", (credit,)).description]
bd = dict(zip(cols, bill))
check("bill query: shows the effective date and keeps the original date", bd["effective_time"] == day(d_today, 10) and bd["original_time"] == day(d_today, 10))
sh.correct('SALE', credit, day(d_yest, 14), reason="again")
bd = dict(zip(cols, db.execute(BILL_SUMMARY + " WHERE s.id = ?", (credit,)).fetchone()))
check("bill query after correction: effective moves, original and created_at stay", (bd["effective_time"], bd["original_time"], bd["created_at"]) == (day(d_yest, 14), day(d_today, 10), day(d_today, 10) + 5), bd)
mine = db.execute(BILL_SUMMARY + " WHERE s.customer_id = ? ORDER BY s.effective_time DESC, s.id DESC", (ali,)).fetchall()
check("customer bill list orders by effective date", [r[cols.index("effective_time")] for r in mine] == sorted([r[cols.index("effective_time")] for r in mine], reverse=True))
sh.correct('SALE', credit, day(d_today, 10), reason="restore", now=1000)

# ------------------------------------------------------------------ 11. query plans and volume
plan = " ".join(str(r) for r in rows(db, "EXPLAIN QUERY PLAN " + q("SALES_SUMMARY", today)))
check("correction lookup per row uses its index (no scan of date_corrections)", "index_date_corrections_target" in plan and "SCAN c" not in plan, plan)
import time, random
big = fresh(); bs = Shop(big); random.seed(7)
custs = [bs.customer(f"C{i}", f"+92300{i:06d}") for i in range(2000)]
big.execute("BEGIN")
for i in range(20000):
    c = random.choice(custs) if i % 3 else None
    t = day(random.randint(0, 400), random.randint(0, 23), random.randint(0, 59))
    total = random.randint(1, 50) * 100
    paid = total if c is None else random.choice([0, total // 2, total])
    bs.sale(c, t, total, paid, [(1 + i % 3, 1000, ['kg', 'piece', 'packet'][i % 3], total, 10)])
for i in range(8000):
    bs.payment(random.choice(custs), day(random.randint(0, 400), 12), random.randint(1, 20) * 100)
big.execute("COMMIT")
month = (day(300, 0), day(330, 0))
def timed(name, sql, limit_s=1.5):
    t0 = time.perf_counter(); r = big.execute(sql).fetchall(); dt = time.perf_counter() - t0
    check(f"20,000 bills / 8,000 payments: {name} in {dt*1000:.0f} ms", dt < limit_s)
    return r
timed("sales summary (month)", q("SALES_SUMMARY", month))
timed("sales points (month)", q("SALES_POINTS", month))
timed("payments summary (month)", q("PAYMENTS_SUMMARY", month))
timed("customer report (month, 50 rows)", q("CUSTOMER_REPORT", month, limit=50))
timed("top outstanding (5)", q("TOP_OUTSTANDING", limit=5))
timed("product sales (month)", q("PRODUCT_SALES", month))
timed("recent transactions (20)", q("TRANSACTIONS", limit=20))
timed("outstanding totals", Q["OUTSTANDING_TOTALS"])
check("big data: cash + credit = total", (lambda r: r[2] + r[3] == r[1])(one(big, q("SALES_SUMMARY"))))

# ------------------------------------------------------------------ 12. empty database
e = fresh()
check("empty database: every summary is zero", one(e, q("SALES_SUMMARY", today)) == (0, 0, 0, 0, 0, 0) and one(e, q("PAYMENTS_SUMMARY", today)) == (0, 0)
      and one(e, Q["OUTSTANDING_TOTALS"]) == (0, 0) and rows(e, q("TRANSACTIONS")) == [] and rows(e, q("PRODUCT_SALES", today)) == []
      and one(e, q("COST_COVERAGE", today)) == (0, 0, 0) and one(e, Q["TRANSACTION_COUNT"]) == (0,))
print(f"\nALL {passed} CHECKS PASSED")
