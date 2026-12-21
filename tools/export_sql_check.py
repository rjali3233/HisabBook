"""Report export SQL check. Runs the REAL schema (v1..v8) and the REAL report/export SQL text extracted from the Kotlin
sources against SQLite (Python sqlite3 - NOT through the app). Needs only python3.  Usage: python3 tools/export_sql_check.py
Checks the two new read-only queries (SALES_DETAIL, PAYMENTS_DETAIL) against the existing summaries, date-range
filtering, reversed rows, outstanding totals, expenses, and that exporting changes nothing."""
import pathlib, re, sys
HERE = pathlib.Path(__file__).resolve().parent
src = (HERE / "audit_fix_sql_check.py").read_text()
exec(compile(src[:src.index("# ===================================================================== audit fix checks")], "helpers", "exec"))

def expenses_v8():
    text = (ROOT / "ExpensesSchema.kt").read_text()
    names = re.search(r'listOf\((.*?)\)\.joinToString', text, re.S).group(1)
    unchanged = " OR ".join(f"NEW.{f} IS NOT OLD.{f}" for f in re.findall(r'"(\w+)"', names))
    text = text[text.index("val statements"):]
    return [(m.group(1) or m.group(2)).strip().replace("$EXPENSE_FIELDS_UNCHANGED", unchanged)
            for m in re.finditer(r'"""(.*?)"""|^\s*"((?:CREATE|ALTER) [^"]*)"', text, re.S | re.M)]
V8 = expenses_v8()

db = fresh(upto=7)
for s in V8: db.execute(s)

class S2(Shop):
    def __init__(self, db):
        self.db = db; self.bill = 0; self.req = 0
        self.p = {}
        for name, unit, price, cost, track in [("Rice", "kg", 17000, 12000, 1), ("Soap", "piece", 5000, None, 1),
                                               ("چائے کی پتی", "packet", 90000, 70000, 1), ("Sugar, \"fine\"", "kg", 15000, 11000, 0)]:
            self.p[name] = db.execute("INSERT INTO products(name,unit_id,selling_price_minor,purchase_price_minor,track_stock,min_stock_milli,created_at,updated_at) VALUES(?,?,?,?,?,5000,1,1)",
                                      (name, uid(db, unit), price, cost, track)).lastrowid
    def bill_(self, cust, t, total, paid, items, disc=0):
        self.bill += 1; self.req += 1
        rem = total - paid
        status = 'PAID' if rem == 0 else ('UNPAID' if paid == 0 else 'PARTIAL')
        sid = db.execute("INSERT INTO sales(request_id,bill_number,customer_id,currency_code,sale_time,subtotal_minor,item_discount_minor,bill_discount_minor,total_minor,paid_minor,remaining_minor,status,note,created_at) VALUES(?,?,?,?,?,?,0,?,?,?,?,?,?,?)",
                         (f"r{self.req}", self.bill, cust, 'PKR', t, total + disc, disc, total, paid, rem, status, "نوٹ, with comma" if self.bill == 2 else None, t + 5)).lastrowid
        for n, (name, qty, ucode, net, cost) in enumerate(items, 1):
            u = uid(db, ucode)
            db.execute("INSERT INTO sale_items(sale_id,line_no,product_id,product_name,rate_minor,catalog_rate_minor,rate_unit_id,rate_unit_name,rate_unit_symbol,qty_milli,qty_unit_id,qty_unit_name,qty_unit_symbol,gross_minor,discount_minor,net_minor,purchase_price_minor,cost_minor) VALUES(?,?,?,?,1,1,?,'x','x',?,?,'x','x',?,0,?,NULL,?)",
                       (sid, n, self.p[name], name, u, qty, u, net, net, cost))
        if cust and rem > 0:
            db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,sale_id) VALUES(?,'SALE',?,?,?)", (cust, rem, t, sid))
        return sid

sh = S2(db)
ali   = sh.customer("علی خان", "03001234567")
ahmed = sh.customer("Ahmed, Traders", "+92 300 7654321")
bill  = sh.customer('Bilal "Bill" Shah')
evil  = sh.customer("=HYPERLINK(\"http://x\")")
fatima= sh.customer("فاطمہ بی بی", opening=50000)
old   = sh.customer("Archived Owes", opening=7777, archived=1)

FROM, TO = day(0, 0), day(31, 0)          # a month: [FROM, TO)
s_before = sh.bill_(ali, FROM - 1, 1000, 1000, [("Rice", 1000, 'kg', 1000, 700)])              # 1ms before: OUT
s_first  = sh.bill_(ali, FROM, 25050, 5050, [("Rice", 2500, 'kg', 25050, 17500)])               # exactly FROM: IN
s_walk   = sh.bill_(None, day(3), 12000, 12000, [("Soap", 2000, 'piece', 12000, None)])          # walk-in, no cost
s_urdu   = sh.bill_(ahmed, day(5), 90000, 0, [("چائے کی پتی", 1000, 'packet', 90000, 70000)])
s_mixed  = sh.bill_(bill, day(7), 31500, 31500, [("Rice", 500, 'kg', 8500, 6000), ("Rice", 1500, 'g', 100, 80), ("Sugar, \"fine\"", 2000, 'kg', 22900, None)], disc=0)
s_rev    = sh.bill_(evil, day(9), 5000, 0, [("Soap", 1000, 'piece', 5000, None)])
s_last   = sh.bill_(fatima, TO - 1, 4000, 0, [("Rice", 250, 'kg', 4000, 3000)])                 # last ms: IN
s_to     = sh.bill_(fatima, TO, 9999, 0, [("Rice", 100, 'kg', 9999, 1200)])                     # exactly TO: OUT
s_late   = sh.bill_(ali, day(40), 8000, 8000, [("Rice", 100, 'kg', 8000, 6000)])                # after: OUT
s_fix    = sh.bill_(ali, day(-5), 6000, 6000, [("Rice", 100, 'kg', 6000, 4000)])                # corrected INTO range
sh.reverse_sale(s_rev, day(10))
sh.correct('SALE', s_fix, day(12))
pay1 = sh.payment(ali, day(4), 10000)
pay2 = sh.payment(ahmed, day(6), 30000)
pay_rev = sh.payment(evil, day(8), 2000); sh.reverse_payment(pay_rev, day(8, 13))
pay_out = sh.payment(ali, day(35), 999)                                                         # outside
pay_edge = sh.payment(fatima, FROM, 1)                                                          # exactly FROM
def exp(req, cat, amt, t, desc=None, status=None):
    eid = db.execute("INSERT INTO expenses(request_id,category,description,amount_minor,currency_code,expense_time,business_date,tz_id,created_at) VALUES(?,?,?,?,'PKR',?,'2026-01-01','Asia/Karachi',?)", (req, cat, desc, amt, t, t + 1)).lastrowid
    return eid
e1 = exp("e1", "Rent", 100000, day(2), "دکان کا کرایہ, مارچ")
e2 = exp("e2", "Electricity", 25500, day(8))
e3 = exp("e3", "Tea", 500, day(9), 'He said "ok"')
db.execute("UPDATE expenses SET status='VOIDED', void_reason='typo', voided_at=? WHERE id=?", (day(9, 15), e3))
exp("e4", "Rent", 100000, day(-20))                                                              # outside

rng = (FROM, TO)
def snapshot(): return {t: rows(db, f"SELECT * FROM {t} ORDER BY 1") for t in
                        ["sales", "sale_items", "customer_ledger", "customers", "products", "expenses", "date_corrections", "stock_movements"]}
before = snapshot(); changes0 = db.total_changes

# ---- new SQL is read-only text
for name in ("SALES_DETAIL", "PAYMENTS_DETAIL"):
    check(f"{name} is a SELECT with no write keyword", Q[name].lstrip().upper().startswith("SELECT") and
          not re.search(r"\b(INSERT|UPDATE|DELETE|DROP|ALTER|CREATE)\b", Q[name], re.I))

# ---- sales detail vs sales summary
det = rows(db, q("SALES_DETAIL", rng, -1, 0))
summ = one(db, q("SALES_SUMMARY", rng))
live = [r for r in det if r[7] != 'REVERSED']
check("LIMIT -1 returns every bill of the period (7 bills incl. 1 reversed, boundaries and the corrected bill)", len(det) == 7, str(len(det)))
check("bill at exactly FROM is in, 1 ms before FROM is out", s_first and any(r[0] == 2 for r in det) and not any(r[0] == 1 for r in det))
check("bill at last millisecond is in, bill at exactly TO is out", any(r[0] == 7 for r in det) and not any(r[0] == 8 for r in det))
check("bill after the period is out", not any(r[0] == 9 for r in det))
check("corrected bill appears at its EFFECTIVE date, original sale_time untouched",
      any(r[0] == 10 and r[1] == day(12) for r in det) and one(db, f"SELECT sale_time FROM sales WHERE id={s_fix}")[0] == day(-5))
check("details are oldest first", [r[1] for r in det] == sorted(r[1] for r in det))
check("count of non-reversed rows == SALES_SUMMARY count", len(live) == summ[0], f"{len(live)} vs {summ[0]}")
check("sum(total) of non-reversed rows == SALES_SUMMARY total", sum(r[3] for r in live) == summ[1])
check("sum(paid) == summary cash, sum(remaining) == summary credit", sum(r[4] for r in live) == summ[2] and sum(r[5] for r in live) == summ[3])
check("cash + credit == total", summ[2] + summ[3] == summ[1])
check("reversed bill is listed with status REVERSED and excluded from totals", [r for r in det if r[0] == 6][0][7] == 'REVERSED')
rv = one(db, q("REVERSED_SALES", rng))
check("reversed count/amount == REVERSED_SALES", (rv[0], rv[1]) == (1, 5000) and sum(r[3] for r in det if r[7] == 'REVERSED') == rv[1])
check("walk-in bill has NULL customer", [r for r in det if r[0] == 3][0][2] is None)
check("Urdu customer name survives", any(r[2] == "علی خان" for r in det))
check("Urdu bill note with a comma survives", [r for r in det if r[0] == 2][0][8] == "نوٹ, with comma")
check("discount column", all(r[6] == 0 for r in det))

# ---- payments detail vs payments summary
pd = rows(db, q("PAYMENTS_DETAIL", rng, -1, 0))
ps = one(db, q("PAYMENTS_SUMMARY", rng)); pr = one(db, q("PAYMENTS_REVERSED", rng))
okp = [r for r in pd if r[4] == 0]; rvp = [r for r in pd if r[4] == 1]
check("payments: 4 rows in range (3 counted + 1 reversed); outside payment excluded", len(pd) == 4 and not any(r[3] == 999 for r in pd), str(pd))
check("payments at exactly FROM included", any(r[3] == 1 for r in pd))
check("sum of counted payments == PAYMENTS_SUMMARY (amount positive)", sum(r[3] for r in okp) == ps[1] and len(okp) == ps[0])
check("reversed payment listed, == PAYMENTS_REVERSED, not in total", len(rvp) == pr[0] == 1 and rvp[0][3] == pr[1] == 2000)
check("payments are NOT sales: sales total unchanged by payments", summ[1] == sum(r[3] for r in live))
check("payment rows oldest first", [r[1] for r in pd] == sorted(r[1] for r in pd))

# ---- filters: narrower custom range, and all time
sub = (day(4), day(8))
d2 = rows(db, q("SALES_DETAIL", sub, -1, 0)); s2 = one(db, q("SALES_SUMMARY", sub))
check("custom range returns only bills inside it and still reconciles", {r[0] for r in d2} == {4, 5} and sum(r[3] for r in d2 if r[7] != 'REVERSED') == s2[1])
dall = rows(db, q("SALES_DETAIL", (0, 2**63 - 1), -1, 0))
check("all-time returns all 10 bills", len(dall) == 10)
check("a custom range does NOT return all-time rows", len(d2) < len(dall))
check("empty range returns no rows (no invented data)", rows(db, q("SALES_DETAIL", (day(100), day(101)), -1, 0)) == [] and rows(db, q("PAYMENTS_DETAIL", (day(100), day(101)), -1, 0)) == [])

# ---- outstanding
out = rows(db, q("TOP_OUTSTANDING", rng, -1, 0)); ot = one(db, q("OUTSTANDING_TOTALS"))
check("outstanding list with LIMIT -1 == OUTSTANDING_TOTALS (count and amount)", len(out) == ot[0] and sum(r[3] for r in out) == ot[1], f"{len(out)} {ot}")
check("archived customer who owes is included", any(r[1] == "Archived Owes" for r in out))
check("Urdu and quoted names in outstanding", any(r[1] == "فاطمہ بی بی" for r in out))
check("outstanding is a current balance: independent of the period", rows(db, q("TOP_OUTSTANDING", (day(100), day(101)), -1, 0)) == out)

# ---- expenses
el = rows(db, q("EXPENSE_LIST", rng, -1, 0)); es = one(db, q("EXPENSE_SUMMARY", rng)); ev = one(db, q("EXPENSE_VOIDED", rng))
act = [r for r in el if r[5] == 'ACTIVE']
check("expense list (LIMIT -1) has 3 rows in range, outside expense excluded", len(el) == 3)
check("active expenses == EXPENSE_SUMMARY, voided == EXPENSE_VOIDED", (len(act), sum(r[3] for r in act)) == es and (1, 500) == ev, f"{es} {ev}")
check("voided expense is marked and carries its reason", [r for r in el if r[0] == e3][0][6] == 'typo')
check("Urdu expense description with comma survives", any(r[2] == "دکان کا کرایہ, مارچ" for r in el))

# ---- product sales & cost coverage (existing queries the PDF/CSV use)
ps_rows = rows(db, q("PRODUCT_SALES", rng)); cc = one(db, q("COST_COVERAGE", rng))
check("product-wise net sales == sum of line nets of in-range, non-reversed bills (168550); reversed/out-of-range excluded",
      sum(r[ [d[0] for d in db.execute(q("PRODUCT_SALES", rng)).description].index("net_minor") ] for r in ps_rows) == 168550)
check("cost coverage reports missing cost lines (Soap walk-in + Sugar)", cc[0] - cc[1] == 2, str(cc))

# ---- nothing changed
after = snapshot()
check("exporting writes nothing: every table identical before/after all export queries", before == after)
check("no change counter movement (no INSERT/UPDATE/DELETE executed)", db.total_changes == changes0)
db.commit() if db.in_transaction else None
print(f"\nALL {passed} CHECKS PASSED")
