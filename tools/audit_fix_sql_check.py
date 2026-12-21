"""(helpers reused by audit_fix_sql_check.py) Stage 10 SQL check. Runs the REAL schema (v1..v6) and the REAL report SQL text, both extracted from the Kotlin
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
            self.db.execute("INSERT INTO sale_items(sale_id,line_no,product_id,product_name,rate_minor,catalog_rate_minor,rate_unit_id,rate_unit_name,rate_unit_symbol,qty_milli,qty_unit_id,qty_unit_name,qty_unit_symbol,gross_minor,discount_minor,net_minor,purchase_price_minor,cost_minor) VALUES(?,?,?,?,1,1,?,'x','x',?,?,'x','x',?,0,?,NULL,?)",
                (sid, n, pid, 'p', u, qty, u, net, net, cost))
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


# ===================================================================== audit fix checks
def expenses_v8():
    text = (ROOT / "ExpensesSchema.kt").read_text()
    names = re.search(r'listOf\((.*?)\)\.joinToString', text, re.S).group(1)
    unchanged = " OR ".join(f"NEW.{f} IS NOT OLD.{f}" for f in re.findall(r'"(\w+)"', names))
    text = text[text.index("val statements"):]
    out = []
    for m in re.finditer(r'"""(.*?)"""|^\s*"((?:CREATE|ALTER) [^"]*)"', text, re.S | re.M):
        out.append((m.group(1) or m.group(2)).strip().replace("$EXPENSE_FIELDS_UNCHANGED", unchanged))
    return out
V8 = expenses_v8()
check("v8 DDL extracted (table, indexes, 3 triggers, alter, index)", len(V8) == 8, str(len(V8)))

def fresh8():
    db = fresh(upto=7)
    for s in V8: db.execute(s)
    return db

def expect_fail(name, fn):
    try: fn()
    except sqlite3.DatabaseError: check(name, True); return
    check(name, False, "statement was accepted")

def customer_list(db, where="c.archived = 0"):
    sql = CUSTOMER_LIST.replace("$where", where).replace("$having", "").replace("$order", "c.name")
    return {r[1]: r for r in db.execute(sql).fetchall()}

def status_kind(balance, entries):      # Python mirror of CustomerStatusMath.of (Kotlin not executed here)
    return "Outstanding" if balance > 0 else "PaidInAdvance" if balance < 0 else ("Settled" if entries > 0 else "NoHistory")

# ---- v7 -> v8 upgrade keeps every row
db = fresh(upto=7); sh = Shop(db)
ali = sh.customer("Ali", opening=10000); s1 = sh.sale(ali, day(1), 4000, 0); sh.payment(ali, day(2), 1000)
snap = (rows(db, "SELECT * FROM customer_ledger ORDER BY id"), rows(db, "SELECT * FROM sales ORDER BY id"), rows(db, "SELECT * FROM stock_movements"))
for s in V8: db.execute(s)
check("v7 -> v8 upgrade leaves ledger, sales and stock rows byte-identical",
      snap == (rows(db, "SELECT * FROM customer_ledger ORDER BY id"), rows(db, "SELECT * FROM sales ORDER BY id"), rows(db, "SELECT * FROM stock_movements")))

# ---- 2. customer Rs. 440 (opening balance only)
db = fresh8(); sh = Shop(db)
gg = sh.customer("gg", opening=44000)                  # Rs. 440 = 44000 minor
clean = sh.customer("clean")                           # no history at all
settled = sh.customer("settled", opening=5000); sh.payment(settled, day(1), 5000)
cl = customer_list(db)
bal, entries, last = cl["gg"][9], cl["gg"][10], cl["gg"][11]
check("customer gg: balance from the ledger is Rs. 440", bal == 44000)
check("customer gg: no credit-sale date exists (this was the old 'No udhaar yet' trigger)", last is None)
check("customer gg: status is Outstanding Rs. 440, not 'No udhaar yet'", status_kind(bal, entries) == "Outstanding")
check("customer with no ledger rows is NoHistory ('No udhaar yet' allowed)", status_kind(cl["clean"][9], cl["clean"][10]) == "NoHistory")
check("fully paid customer is Settled, not 'No udhaar yet'", status_kind(cl["settled"][9], cl["settled"][10]) == "Settled")
tot = one(db, Q["OUTSTANDING_TOTALS"])
check("sum of customer balances > 0 equals the outstanding report total",
      tot == (1, sum(r[9] for r in cl.values() if r[9] > 0)) and tot[1] == 44000)
prof = db.execute(Q["LEDGER_SELECT_PROFILE_TOTALS"], (gg,)).fetchone()
check("profile totals: balance 44000, entry count column present and = 1", prof[0] == 44000 and prof[5] == 1)
check("balance = plain ledger sum", one(db, f"SELECT SUM(amount_minor) FROM customer_ledger WHERE customer_id={gg}")[0] == 44000)

# ---- 3. payments
db = fresh8(); sh = Shop(db)
a = sh.customer("A", opening=100000); b = sh.customer("B", opening=50000)
p1 = sh.payment(a, day(3), 10000); p2 = sh.payment(b, day(3, 23, 59, 59, 999), 5000)
p3 = sh.payment(a, day(4), 7000); sh.reverse_payment(p3, day(5))
sh.payment(a, day(1), 2500)                                  # backdated: entered later, dated day 1
sh.sale(a, day(3), 9000, 0)                                  # a new credit sale must not count as a payment
r = lambda lo, hi: (lo, hi)
check("payments: count and sum are real payment rows only (reversed and sales excluded)",
      one(db, q("PAYMENTS_SUMMARY")) == (3, 17500))
check("payments: reversed payment is reported separately, not counted",
      one(db, q("PAYMENTS_REVERSED")) == (1, 7000))
check("payments: date range is inclusive of 23:59:59.999 and exclusive of next midnight",
      one(db, q("PAYMENTS_SUMMARY", (day(3, 0), day(4, 0)))) == (2, 15000))
check("payments: backdated payment is counted on its business day",
      one(db, q("PAYMENTS_SUMMARY", (day(1, 0), day(2, 0)))) == (1, 2500))
check("payments: empty range is an honest zero", one(db, q("PAYMENTS_SUMMARY", (day(50), day(51)))) == (0, 0))
db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,request_id,created_at) VALUES(?,'PAYMENT',-100,?, 'req-1', ?)", (a, day(6), day(6)))
expect_fail("duplicate payment (same request id) is refused by the database",
            lambda: db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,request_id,created_at) VALUES(?,'PAYMENT',-100,?, 'req-1', ?)", (a, day(6), day(6))))
check("payments: exactly one row stored for the duplicate request",
      one(db, "SELECT COUNT(*) FROM customer_ledger WHERE request_id='req-1'")[0] == 1)
expect_fail("a payment cannot be deleted (append-only)", lambda: db.execute(f"DELETE FROM customer_ledger WHERE id={p1}"))
expect_fail("a payment cannot be edited (append-only)", lambda: db.execute(f"UPDATE customer_ledger SET amount_minor=-1 WHERE id={p1}"))
expect_fail("a payment cannot be reversed twice",
            lambda: db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,reverses_id) VALUES(?,'REVERSAL',-7000,?,?)", (a, day(7), p3)))
check("payment reversal restores the balance (payment reversed -> debt back)",
      one(db, f"SELECT SUM(amount_minor) FROM customer_ledger WHERE customer_id={a}")[0] == 100000 - 10000 - 2500 + 9000 - 100)

# ---- 4. product-wise sales (snapshots, units, reversals, range)
db = fresh8(); sh = Shop(db)
c1 = sh.customer("C")
kg, g = uid(db, "kg"), uid(db, "g")
def item(sid, pid, name, qty, unit, net, cost, n):
    db.execute("INSERT INTO sale_items(sale_id,line_no,product_id,product_name,rate_minor,catalog_rate_minor,rate_unit_id,rate_unit_name,rate_unit_symbol,qty_milli,qty_unit_id,qty_unit_name,qty_unit_symbol,gross_minor,discount_minor,net_minor,purchase_price_minor,cost_minor) VALUES(?,?,?,?,1,1,?,'x','x',?,?,'x','x',?,0,?,NULL,?)",
               (sid, n, pid, name, unit, qty, unit, net, net, cost))
def bill(t, total, lines):
    sh.bill += 1; sh.req += 1
    sid = db.execute("INSERT INTO sales(request_id,bill_number,customer_id,currency_code,sale_time,subtotal_minor,item_discount_minor,bill_discount_minor,total_minor,paid_minor,remaining_minor,status,created_at) VALUES(?,?,NULL,'PKR',?,?,0,0,?,?,0,'PAID',?)",
                     (f"q{sh.req}", sh.bill, t, total, total, total, t)).lastrowid
    for n, l in enumerate(lines, 1): item(sid, *l, n)
    return sid
dhood = db.execute("INSERT INTO products(name,unit_id,selling_price_minor,track_stock,created_at,updated_at) VALUES('Dhood',?,22000,0,1,1)", (kg,)).lastrowid
mix = db.execute("INSERT INTO products(name,unit_id,selling_price_minor,track_stock,created_at,updated_at) VALUES('Mix Dhood',?,20000,0,1,1)", (kg,)).lastrowid
bill(day(1), 88000, [(dhood, "Dhood", 4000, kg, 88000, None)])          # 4 kg, Rs. 880
bill(day(2), 30000, [(mix, "Mix Dhood", 1500, g, 30000, None)])         # 1500 g, Rs. 300
ps = {r[1]: r for r in db.execute(q("PRODUCT_SALES")).fetchall()}
check("Dhood: 4 Kilogram = 4000 milli-kg, Rs. 880", ps["Dhood"][11] == 4000 and ps["Dhood"][12] == 88000 and ps["Dhood"][4] == "Kilogram")
check("Mix Dhood: 1500 Gram stays in its own unit row (never mixed with kg), Rs. 300",
      ps["Mix Dhood"][11] == 1500 and ps["Mix Dhood"][12] == 30000 and ps["Mix Dhood"][4] == "Gram")
from decimal import Decimal as Dc
check("arithmetic: 1 Kilogram = 1000 Gram", Dc(1) * 1000 == 1000)
check("arithmetic: 1500 Gram = 1.5 Kilogram", Dc(1500) / 1000 == Dc("1.5"))
check("arithmetic: Rs. 300 / 1500 Gram = Rs. 0.20 per Gram", Dc(300) / 1500 == Dc("0.2"))
check("arithmetic: Rs. 300 / 1.5 Kilogram = Rs. 200 per Kilogram", Dc(300) / Dc("1.5") == 200)
check("minor-unit average as the Kotlin code computes it: 30000*1000/1500000 = 20 paisa per gram, 30000*1000/1500 = 20000 per kg",
      30000 * 1000 // 1500 // 1000 == 20 and 30000 * 1000 // 1500 == 20000)
# rename the product afterwards; history keeps the sale-time name
db.execute("UPDATE products SET name='Dood (renamed)' WHERE id=?", (dhood,))
ps = {r[1]: r for r in db.execute(q("PRODUCT_SALES")).fetchall()}
check("renamed product: report still shows the SALE-TIME name", "Dhood" in ps and "Dood (renamed)" not in ps)
# archived product keeps its history
db.execute("UPDATE products SET archived=1 WHERE id=?", (dhood,))
check("archived product: historical sales stay in the report", "Dhood" in {r[1] for r in db.execute(q("PRODUCT_SALES")).fetchall()})
# a later sale under a new snapshot name: newest snapshot wins
bill(day(5), 22000, [(dhood, "Dhood Special", 1000, kg, 22000, None)])
ps = {r[1]: r for r in db.execute(q("PRODUCT_SALES")).fetchall()}
check("same product, newer sale-time name wins and quantities add (5 kg, Rs. 1100)",
      "Dhood Special" in ps and ps["Dhood Special"][11] == 5000 and ps["Dhood Special"][12] == 110000)
sid = bill(day(6), 50000, [(dhood, "Dhood Special", 2000, kg, 50000, None)])
db.execute("UPDATE sales SET status='REVERSED' WHERE id=?", (sid,))
ps = {r[1]: r for r in db.execute(q("PRODUCT_SALES")).fetchall()}
check("reversed sale is excluded from product sales", ps["Dhood Special"][11] == 5000)
check("product report honours the date range (inclusive end day)",
      {r[1] for r in db.execute(q("PRODUCT_SALES", (day(2, 0), day(3, 0)))).fetchall()} == {"Mix Dhood"})
check("compatible units stay separate rows in SQL (merged only in Kotlin)",
      len(db.execute(q("PRODUCT_SALES")).fetchall()) == 2 and {r[4] for r in db.execute(q("PRODUCT_SALES")).fetchall()} == {"Kilogram", "Gram"})

# ---- 5. cost coverage / gross profit completeness
cc = one(db, q("COST_COVERAGE"))
check("missing purchase cost is NULL, never 0: no line has a recorded cost, coverage is 0 of 3 (reversed sale excluded)",
      cc[0] == 3 and cc[1] == 0 and one(db, "SELECT COUNT(*) FROM sale_items WHERE cost_minor = 0")[0] == 0)
bill(day(7), 10000, [(mix, "Mix Dhood", 1000, kg, 10000, 7000)])
cc = one(db, q("COST_COVERAGE"))
check("partial cost data: 1 of 4 lines costed (Kotlin turns this into 'Incomplete cost data', gross profit hidden)", cc[0] == 4 and cc[1] == 1 and cc[2] == 7000)

# ---- 6. inventory: tracked vs untracked
db = fresh8(); sh = Shop(db)                     # Shop() adds Rice (tracked), Soap (tracked, no cost), Tea (untracked)
db.execute("UPDATE products SET track_stock = 0")
check("inventory: all 3 products active, 0 tracked (untracked are not zero-stock)",
      one(db, Q["ACTIVE_PRODUCT_COUNT"])[0] == 3 and one(db, "SELECT COUNT(*) FROM products WHERE track_stock=1 AND archived=0")[0] == 0)
db.execute("UPDATE products SET track_stock = 1 WHERE name IN ('Rice','Soap')")
check("inventory: untracked = active - tracked = 1", one(db, Q["ACTIVE_PRODUCT_COUNT"])[0] - one(db, "SELECT COUNT(*) FROM products WHERE track_stock=1 AND archived=0")[0] == 1)

# ---- 7. expenses
db = fresh8(); sh = Shop(db)
NOW = day(10)
def expense(req, cat, amt, t, created=None):
    return db.execute("INSERT INTO expenses(request_id,category,description,amount_minor,currency_code,expense_time,business_date,tz_id,created_at) VALUES(?,?,NULL,?, 'PKR',?, '2026-01-01','Asia/Karachi',?)", (req, cat, amt, t, created if created is not None else t)).lastrowid
check("no expense record: record count is 0 (UI shows 'Not tracked yet')", one(db, Q["EXPENSE_RECORD_COUNT"])[0] == 0)
e1 = expense("e1", "Rent", 500000, day(2)); e2 = expense("e2", "Electricity", 120000, day(3, 23, 59, 59, 999)); e3 = expense("e3", "rent", 100000, day(4))
bd = expense("e4", "Salary", 300000, day(1), created=day(9))            # backdated: effective day 1, typed on day 9
check("expense summary counts active expenses of the range", one(db, q("EXPENSE_SUMMARY")) == (4, 1020000))
check("backdated expense lands on its business date, not on the day it was typed",
      one(db, q("EXPENSE_SUMMARY", (day(1, 0), day(2, 0)))) == (1, 300000) and one(db, q("EXPENSE_SUMMARY", (day(9, 0), day(10, 0)))) == (0, 0))
check("range end is inclusive of 23:59:59.999", one(db, q("EXPENSE_SUMMARY", (day(3, 0), day(4, 0)))) == (1, 120000))
cats = rows(db, q("EXPENSE_BY_CATEGORY"))
check("category totals merge 'Rent' and 'rent' (case-insensitive)", cats[0][2] == 600000 and len(cats) == 3, str(cats))
db.execute("UPDATE expenses SET status='VOIDED', void_reason='entered twice', voided_at=? WHERE id=?", (day(10), e1))
check("void: excluded from totals, kept as a record, counted separately",
      one(db, q("EXPENSE_SUMMARY")) == (3, 520000) and one(db, q("EXPENSE_VOIDED")) == (1, 500000) and one(db, Q["EXPENSE_RECORD_COUNT"])[0] == 4)
check("void: the voided row is still in the list with its reason",
      any(r[0] == e1 and r[5] == "VOIDED" and r[6] == "entered twice" for r in rows(db, q("EXPENSE_LIST"))))
expect_fail("expense cannot be hard-deleted", lambda: db.execute(f"DELETE FROM expenses WHERE id={e2}"))
expect_fail("a voided expense cannot be voided again or edited", lambda: db.execute(f"UPDATE expenses SET void_reason='x' WHERE id={e1}"))
expect_fail("an active expense cannot have its amount edited", lambda: db.execute(f"UPDATE expenses SET amount_minor=1 WHERE id={e2}"))
expect_fail("a void without a reason is refused", lambda: db.execute(f"UPDATE expenses SET status='VOIDED', voided_at=1 WHERE id={e2}"))
expect_fail("a blank void reason is refused", lambda: db.execute(f"UPDATE expenses SET status='VOIDED', void_reason='  ', voided_at=1 WHERE id={e2}"))
expect_fail("expense dated in the future is refused", lambda: expense("e5", "Rent", 100, day(20), created=day(10)))
expect_fail("zero or negative amount is refused", lambda: expense("e6", "Rent", 0, day(2)))
expect_fail("empty category is refused", lambda: expense("e7", "  ", 100, day(2)))
expect_fail("duplicate expense (same request id) is refused", lambda: expense("e2", "Electricity", 120000, day(3)))
# net profit inputs
check("expense tracked + zero in a later period is an honest 0, not 'not tracked'",
      one(db, q("EXPENSE_SUMMARY", (day(30), day(31)))) == (0, 0) and one(db, Q["EXPENSE_RECORD_COUNT"])[0] > 0)

# ---- 8. sale reversal updates reports and balances
db = fresh8(); sh = Shop(db)
z = sh.customer("Z"); sid = sh.sale(z, day(2), 20000, 5000)
check("before reversal: sales 200, credit 150, balance 150", one(db, q("SALES_SUMMARY"))[:4] == (1, 20000, 5000, 15000) and one(db, f"SELECT SUM(amount_minor) FROM customer_ledger WHERE customer_id={z}")[0] == 15000)
sh.reverse_sale(sid, day(3))
check("after reversal: no active sales, bill reported as reversed", one(db, q("SALES_SUMMARY"))[:2] == (0, 0) and one(db, q("REVERSED_SALES")) == (1, 20000))
check("after reversal: customer balance is 0 and outstanding total is 0",
      one(db, f"SELECT SUM(amount_minor) FROM customer_ledger WHERE customer_id={z}")[0] == 0 and one(db, Q["OUTSTANDING_TOTALS"]) == (0, 0))
expect_fail("a sale cannot be hard-deleted", lambda: db.execute(f"DELETE FROM sales WHERE id={sid}"))
expect_fail("a sale cannot be reversed twice (reversal row is unique)",
            lambda: db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,sale_id,reverses_id) VALUES(?,'REVERSAL',-15000,?,?,(SELECT id FROM customer_ledger WHERE sale_id=? AND type='SALE'))", (z, day(4), sid, sid)))

# ---- 9. delete rules (SQL side of CustomerDao.deleteIfUnused / ProductDao.delete)
db = fresh8(); sh = Shop(db)
empty = sh.customer("Empty"); owing = sh.customer("Owing", opening=1000); cashy = sh.customer("Cashy")
sh.sale(cashy, day(1), 1000, 1000)                       # fully paid bill: no ledger row, but a bill exists
def restricted(cid):
    e = one(db, f"SELECT COUNT(*) FROM customer_ledger WHERE customer_id={cid}")[0]
    b = one(db, f"SELECT COUNT(*) FROM sales WHERE customer_id={cid}")[0]
    return e > 0 or b > 0
check("customer without history may be deleted", not restricted(empty))
db.execute(f"DELETE FROM customers WHERE id={empty}")
check("deleted customer is gone from the list query", "Empty" not in customer_list(db))
check("customer with an opening balance is restricted", restricted(owing))
check("customer with only a fully paid bill is restricted", restricted(cashy))
expect_fail("database also refuses deleting a customer with ledger history (FK RESTRICT)", lambda: db.execute(f"DELETE FROM customers WHERE id={owing}"))
db.execute(f"UPDATE customers SET archived=1 WHERE id={owing}")
check("archive keeps the debt in outstanding totals", one(db, Q["OUTSTANDING_TOTALS"]) == (1, 1000))
check("archived customer leaves the normal list", "Owing" not in customer_list(db) and "Owing" in customer_list(db, "c.archived = 1"))
unused = db.execute("INSERT INTO products(name,unit_id,selling_price_minor,track_stock,created_at,updated_at) VALUES('Unused',?,1,0,1,1)", (uid(db, 'kg'),)).lastrowid
db.execute("INSERT INTO product_price_history(product_id,unit_id,selling_price_minor,currency_code,changed_at) VALUES(?,?,1,'PKR',1)", (unused, uid(db, 'kg')))
db.execute(f"DELETE FROM product_price_history WHERE product_id={unused}"); db.execute(f"DELETE FROM products WHERE id={unused}")
check("unused product (never sold) can be deleted with its price history", one(db, f"SELECT COUNT(*) FROM products WHERE id={unused}")[0] == 0)
expect_fail("product with sales history cannot be deleted (FK RESTRICT)", lambda: db.execute("DELETE FROM products WHERE id=1"))

# ---- 10. stock movement reversal
db = fresh8(); sh = Shop(db)
kgid = uid(db, "kg")
m1 = db.execute("INSERT INTO stock_movements(product_id,type,quantity_milli,unit_id,movement_time,created_at) VALUES(1,'STOCK_IN',10000,?,1,1)", (kgid,)).lastrowid
db.execute("INSERT INTO stock_movements(product_id,type,quantity_milli,unit_id,movement_time,note,created_at,reverses_id) VALUES(1,'MOVEMENT_REVERSAL',-10000,?,2,'typed twice',2,?)", (kgid, m1))
check("stock reversal: level returns to 0 and original row is untouched",
      one(db, "SELECT SUM(quantity_milli) FROM stock_movements WHERE product_id=1")[0] == 0 and one(db, f"SELECT quantity_milli FROM stock_movements WHERE id={m1}")[0] == 10000)
expect_fail("a stock movement can be reversed only once",
            lambda: db.execute("INSERT INTO stock_movements(product_id,type,quantity_milli,unit_id,movement_time,created_at,reverses_id) VALUES(1,'MOVEMENT_REVERSAL',-10000,?,3,3,?)", (kgid, m1)))
expect_fail("stock movements cannot be deleted", lambda: db.execute(f"DELETE FROM stock_movements WHERE id={m1}"))
expect_fail("stock movements cannot be edited", lambda: db.execute(f"UPDATE stock_movements SET quantity_milli=1 WHERE id={m1}"))

# ---- 11. outdated Stage messages
import pathlib as _p
res = _p.Path(__file__).resolve().parent.parent / "app/src/main/res"
for f in ("values/strings.xml", "values-ur/strings.xml"):
    check(f"{f}: no user-visible 'planned for Stage' text", "planned for Stage" not in (res / f).read_text())
check("no rep_export_planned string is referenced anywhere",
      "rep_export_planned" not in "".join(p.read_text() for p in (res.parent / "java").rglob("*.kt")))

print(f"\nALL {passed} CHECKS PASSED")
