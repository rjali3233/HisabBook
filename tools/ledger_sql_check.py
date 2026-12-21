"""Runs the real v1-v5 DDL and the SQL constants used by LedgerDao against SQLite.
Usage: ledger_sql_check.py <HisabDatabase.kt> <dump.txt>   (see run_ledger_sql_check.sh)
Inserts that LedgerDao does through ContentValues are repeated here by hand."""
import re, sqlite3, sys
src = open(sys.argv[1]).read()
# DDL of v1..v3 in source order (triple-quoted blocks and single-line "CREATE ..." strings)
ddl = []
for m in re.finditer(r'"""(.*?)"""|^\s*"(CREATE [^"]*)"', src, re.S | re.M):
    ddl.append((m.group(1) or m.group(2)).strip())
parts = open(sys.argv[2]).read().split("\n=====\n")
units, sales, ledger, queries = [[s.strip() for s in p.split("\n-----\n") if s.strip()] for p in parts]
Q = dict(zip(["sale","sale_ledger","sale_stock","mark","entry","already","ledger","profile"], queries))

def fresh(upto4=False):
    db = sqlite3.connect(":memory:"); db.isolation_level = None
    db.execute("PRAGMA foreign_keys=ON")
    for s in ddl: db.execute(s)
    for s in units: db.execute(s)
    for s in sales: db.execute(s)
    if not upto4:
        for s in ledger: db.execute(s)
    return db

ok = 0
def check(name, cond):
    global ok
    if not cond: print("FAIL:", name); sys.exit(1)
    ok += 1; print("ok  ", name)

def raises(db, sql, args=()):
    try: db.execute(sql, args); return False
    except sqlite3.Error as e: return str(e)

def seed(db):
    db.execute("INSERT INTO customers(name,phone,opening_balance_minor,created_at,updated_at) VALUES('Bilal','+923001',50000,1,1)")
    db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time) VALUES(1,'OPENING',50000,1)")
    db.execute("INSERT INTO products(name,unit_id,selling_price_minor,track_stock,created_at,updated_at) VALUES('Rice',(SELECT id FROM units WHERE code='kg'),17000,1,1,1)")
    def sale(req, no, cust, total, paid, t):
        status = 'PAID' if paid >= total else ('UNPAID' if paid == 0 else 'PARTIAL')
        cur = db.execute("INSERT INTO sales(request_id,bill_number,customer_id,currency_code,sale_time,subtotal_minor,item_discount_minor,bill_discount_minor,total_minor,paid_minor,remaining_minor,status,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
            (req,no,cust,'PKR',t,total,0,0,total,paid,total-paid,status,t))
        sid = cur.lastrowid
        db.execute("INSERT INTO sale_items(sale_id,line_no,product_id,product_name,rate_minor,catalog_rate_minor,rate_unit_id,rate_unit_code,rate_unit_name,rate_unit_symbol,qty_milli,qty_unit_id,qty_unit_code,qty_unit_name,qty_unit_symbol,gross_minor,discount_minor,net_minor) VALUES(?,1,1,'Rice',17000,17000,(SELECT id FROM units WHERE code='kg'),'kg','Kilogram','kg',?,(SELECT id FROM units WHERE code='kg'),'kg','Kilogram','kg',?,0,?)",
            (sid, 2000, total, total))
        db.execute("INSERT INTO stock_movements(product_id,type,quantity_milli,unit_id,movement_time,sale_id,created_at) VALUES(1,'SALE',-2000,(SELECT id FROM units WHERE code='kg'),?,?,?)",(t,sid,t))
        if cust and total-paid > 0:
            db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,sale_id) VALUES(?,'SALE',?,?,?)",(cust,total-paid,t,sid))
        return sid
    return sale

def reverse_sale(db, sid, reason, now):
    """Same steps and SQL as LedgerDao.reverseSaleIn."""
    db.execute("BEGIN")
    try:
        r = db.execute(Q["sale"], (sid,)).fetchone()
        if not r: db.execute("ROLLBACK"); return "NotFound"
        if r[1] == 'REVERSED': db.execute("ROLLBACK"); return "AlreadyReversed"
        c = db.execute(Q["sale_ledger"], (sid,)).fetchone()
        if c:
            db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,note,sale_id,reverses_id) VALUES(?,'REVERSAL',?,?,?,?,?)",
                       (c[1], -c[2], now, reason, sid, c[0]))
        for pid, q, uid in db.execute(Q["sale_stock"], (sid,)).fetchall():
            db.execute("INSERT INTO stock_movements(product_id,type,quantity_milli,unit_id,movement_time,sale_id,note,created_at) VALUES(?,'SALE_REVERSAL',?,?,?,?,?,?)",
                       (pid, -q, uid, now, sid, reason, now))
        db.execute(Q["mark"], (sid,))
        db.execute("COMMIT"); return "Reversed"
    except Exception as e:
        db.execute("ROLLBACK"); return "ERR " + str(e)

# ---------- scenario ----------
db = fresh(); sale = seed(db)
s1 = sale("r1", 1, 1, 50000, 20000, 100)   # Rs.500 bill, Rs.200 paid -> Rs.300 credit
s2 = sale("r2", 2, 1, 10000, 10000, 110)   # fully paid, named customer
s3 = sale("r3", 3, None, 8000, 8000, 120)  # cash, no customer
bal = lambda: db.execute("SELECT COALESCE(SUM(amount_minor),0) FROM customer_ledger WHERE customer_id=1").fetchone()[0]
check("balance after bill = opening 500 + credit 300", bal() == 80000)

prof = db.execute(Q["profile"], (1,)).fetchone()
check("profile totals before reversal (balance, credit sales, payments, count)", prof[:4] == (80000, 30000, 0, 1))

check("reverse bill 1 succeeds", reverse_sale(db, s1, "Wrong customer", 200) == "Reversed")
check("balance restored to opening after reversal (spec case 9)", bal() == 50000)
check("bill status REVERSED", db.execute("SELECT status FROM sales WHERE id=?", (s1,)).fetchone()[0] == "REVERSED")
st = db.execute("SELECT COALESCE(SUM(quantity_milli),0) FROM stock_movements WHERE sale_id=?", (s1,)).fetchone()[0]
check("stock of that bill nets to zero", st == 0)
check("second reversal reports AlreadyReversed and writes nothing",
      reverse_sale(db, s1, "again", 300) == "AlreadyReversed" and db.execute("SELECT COUNT(*) FROM customer_ledger WHERE type='REVERSAL'").fetchone()[0] == 1)
check("unique index blocks a duplicate reversal row",
      raises(db, "INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,reverses_id) VALUES(1,'REVERSAL',-30000,400,(SELECT id FROM customer_ledger WHERE type='SALE'))") is not False)
check("reversing a paid-in-full named-customer bill needs no ledger row", reverse_sale(db, s2, "Returned", 210) == "Reversed" and bal() == 50000)
check("reversing a cash bill works", reverse_sale(db, s3, "Returned", 220) == "Reversed")
check("unknown bill -> NotFound", reverse_sale(db, 999, "x", 1) == "NotFound")

rows = db.execute(Q["ledger"], (1,)).fetchall()
check("ledger read: opening, sale, reversal in order", [r[2] for r in rows] == ["OPENING","SALE","REVERSAL"])
check("ledger read: sale row is flagged reversed and has bill number", rows[1][9] == 1 and rows[1][8] == 1)
check("ledger read: reversal row points at the sale entry", rows[2][7] == rows[1][0] and rows[2][9] == 0)

prof = db.execute(Q["profile"], (1,)).fetchone()
check("profile: reversed credit sale no longer counted; balance 500", prof[0] == 50000 and prof[1] == 0 and prof[2] == 0 and prof[3] == 2)

# payment + payment reversal
db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time) VALUES(1,'PAYMENT',-10000,500)")
check("payment lowers balance", bal() == 40000)
pid = db.execute("SELECT id FROM customer_ledger WHERE type='PAYMENT'").fetchone()[0]
e = db.execute(Q["entry"], (pid,)).fetchone()
check("entry lookup for reversal returns type PAYMENT and amount", e[2] == "PAYMENT" and e[3] == -10000)
check("payment not yet reversed", db.execute(Q["already"], (pid,)).fetchone() is None)
db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,note,reverses_id) VALUES(1,'REVERSAL',10000,510,'Bounced',?)", (pid,))
check("payment reversal restores balance", bal() == 50000)
check("payment now flagged reversed", db.execute(Q["already"], (pid,)).fetchone() is not None)
prof = db.execute(Q["profile"], (1,)).fetchone()
check("profile: reversed payment not counted in payments", prof[2] == 0 and prof[0] == 50000)

# adjustment idempotency
db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,note,request_id) VALUES(1,'ADJUSTMENT',2500,600,'Fix','req-1')")
check("duplicate adjustment request_id rejected", raises(db, "INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,note,request_id) VALUES(1,'ADJUSTMENT',2500,601,'Fix','req-1')") is not False)
check("adjustment changes balance once", bal() == 52500)

# immutability triggers
check("ledger UPDATE blocked", "append-only" in str(raises(db, "UPDATE customer_ledger SET amount_minor=1")))
check("ledger DELETE blocked", "append-only" in str(raises(db, "DELETE FROM customer_ledger")))
check("sale_items UPDATE blocked (price change cannot touch a bill)", "immutable" in str(raises(db, "UPDATE sale_items SET rate_minor=1")))
check("sale_items DELETE blocked", "immutable" in str(raises(db, "DELETE FROM sale_items")))
check("stock_movements UPDATE blocked", "append-only" in str(raises(db, "UPDATE stock_movements SET quantity_milli=0")))
check("stock_movements DELETE blocked", "append-only" in str(raises(db, "DELETE FROM stock_movements")))
check("bill DELETE blocked", "cannot be deleted" in str(raises(db, "DELETE FROM sales")))
check("bill total cannot be edited", "immutable" in str(raises(db, "UPDATE sales SET total_minor=1 WHERE id=1")))
check("bill customer cannot be moved", "immutable" in str(raises(db, "UPDATE sales SET customer_id=NULL WHERE id=2")))
check("reversed bill cannot change status again", "immutable" in str(raises(db, "UPDATE sales SET status='PAID' WHERE id=1")))
db2 = fresh(); sale2 = seed(db2); x = sale2("q", 1, 1, 1000, 0, 5)
check("non-REVERSED status change blocked", "immutable" in str(raises(db2, "UPDATE sales SET status='PAID' WHERE id=1")))
check("one-time REVERSED mark allowed", raises(db2, Q["mark"], (x,)) is False)

# product price change must not alter bills (spec case 8)
before = db.execute("SELECT rate_minor, net_minor FROM sale_items WHERE sale_id=1").fetchone()
db.execute("UPDATE products SET selling_price_minor=99999 WHERE id=1")
check("changing a product price leaves bill lines untouched (spec case 8)",
      db.execute("SELECT rate_minor, net_minor FROM sale_items WHERE sale_id=1").fetchone() == before)

# atomicity: a failing step rolls the whole reversal back
db3 = fresh(); sale3 = seed(db3); y = sale3("z", 1, 1, 5000, 0, 5)
db3.execute("BEGIN")
try:
    db3.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,sale_id,reverses_id) VALUES(1,'REVERSAL',-5000,9,?,(SELECT id FROM customer_ledger WHERE type='SALE'))", (y,))
    db3.execute("INSERT INTO stock_movements(product_id,type,quantity_milli,unit_id,movement_time,created_at) VALUES(9999,'SALE_REVERSAL',1,1,1,1)")  # FK failure
    db3.execute("COMMIT")
except sqlite3.Error:
    db3.execute("ROLLBACK")
check("failed reversal leaves no partial rows", db3.execute("SELECT COUNT(*) FROM customer_ledger WHERE type='REVERSAL'").fetchone()[0] == 0)

# upgrade path: v4 database with data -> apply v5 statements
d4 = fresh(upto4=True); s4 = seed(d4); s4("u", 1, 1, 30000, 0, 50)
for s in ledger: d4.execute(s)
check("v4 -> v5 upgrade keeps data and adds columns", d4.execute("SELECT COUNT(*), SUM(amount_minor) FROM customer_ledger").fetchone() == (2, 80000)
      and d4.execute("SELECT reverses_id, request_id FROM customer_ledger").fetchone() == (None, None))
check("reversal works on an upgraded database", reverse_sale(d4, 1, "test", 99) == "Reversed")

# Query plan sanity: ledger query uses the customer index
plan = " ".join(str(r) for r in db.execute("EXPLAIN QUERY PLAN " + Q["ledger"], (1,)).fetchall())
check("ledger query uses an index", "index_customer_ledger" in plan.lower() or "INDEX" in plan)

# ---- Stage 8: the stock SQL used by StockDao (read from its source so the check cannot drift) ----
import os
stock_src = open(os.path.join(os.path.dirname(sys.argv[1]), "StockDao.kt")).read()
stock_sql = [m for m in re.findall(r'"""(.*?)"""', stock_src, re.S) if "FROM stock_movements" in m]
check("found the two stock queries in StockDao.kt", len(stock_sql) == 2)
LEVEL_SQL = [q for q in stock_sql if "GROUP BY" in q][0]
MOVES_SQL = [q for q in stock_sql if "ORDER BY" in q][0]
s8 = fresh()
s8.execute("INSERT INTO products(name,unit_id,selling_price_minor,track_stock,created_at,updated_at) VALUES('Rice',(SELECT id FROM units WHERE code='kg'),17000,1,1,1)")
kg = s8.execute("SELECT id FROM units WHERE code='kg'").fetchone()[0]
g = s8.execute("SELECT id FROM units WHERE code='g'").fetchone()[0]
def mv(t, q, u, ts, note=None):
    s8.execute("INSERT INTO stock_movements(product_id,type,quantity_milli,unit_id,movement_time,note,created_at) VALUES(1,?,?,?,?,?,?)", (t, q, u, ts, note, ts))
mv("STOCK_IN", 10000, kg, 10); mv("STOCK_OUT", -2500, kg, 20); mv("ADJUSTMENT", -500000, g, 30, "damaged")
rows = s8.execute(LEVEL_SQL, (1,)).fetchall()
by_unit = {r[1]: r[0] for r in rows}
check("level query returns one sum per unit used", len(rows) == 2)
check("level query sums kg movements (10 kg - 2.5 kg)", by_unit[kg] == 7500)
check("level query keeps gram movements separate (-500 g)", by_unit[g] == -500000)
check("level query returns no rows for a product without movements", s8.execute(LEVEL_SQL, (999,)).fetchall() == [])
hist = s8.execute(MOVES_SQL, (1,)).fetchall()
check("history lists newest first", [r[1] for r in hist] == ["ADJUSTMENT", "STOCK_OUT", "STOCK_IN"])
check("history keeps the adjustment note", hist[0][4] == "damaged")
check("manual movements carry no bill", all(r[5] is None and r[6] is None for r in hist))
s8.execute("INSERT OR REPLACE INTO app_settings(key,value) VALUES('allow_negative_stock','0')")
s8.execute("INSERT OR REPLACE INTO app_settings(key,value) VALUES('allow_negative_stock','1')")
check("negative-stock setting is one replaceable row",
      s8.execute("SELECT COUNT(*), MAX(value) FROM app_settings WHERE key='allow_negative_stock'").fetchone() == (1, "1"))
check("stock movement cannot be edited afterwards", "append-only" in str(raises(s8, "UPDATE stock_movements SET quantity_milli=1")))

# ---- Stage 9: payments (SQL taken from LedgerDao/LedgerSchema so the check cannot drift) ----
BAL_SQL = re.search(r'SELECT_CUSTOMER_BALANCE =\s*"([^"]+)"', open(os.path.join(os.path.dirname(sys.argv[1]), "LedgerSchema.kt")).read()).group(1)
dao_src = open(os.path.join(os.path.dirname(sys.argv[1]), "LedgerDao.kt")).read()
check("addPayment stores a NEGATIVE amount of type PAYMENT",
      'put("amount_minor", Math.negateExact(paymentMinor))' in dao_src and "LedgerType.PAYMENT.name" in dao_src)
p9 = fresh()
p9.execute("INSERT INTO customers(name,phone,opening_balance_minor,created_at,updated_at) VALUES('Bilal','+923001',80000,1,1)")
p9.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time) VALUES(1,'OPENING',80000,1)")
def pay(req, amount, t):
    p9.execute("BEGIN")
    if p9.execute(Q["already"] if False else "SELECT id FROM customer_ledger WHERE request_id = ?", (req,)).fetchone():
        p9.execute("ROLLBACK"); return "AlreadySaved"
    p9.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,note,request_id) VALUES(1,'PAYMENT',?,?,?,?)", (-amount, t, "cash", req))
    bal = p9.execute(BAL_SQL, (1,)).fetchone()[0]
    p9.execute("COMMIT"); return bal
check("payment of 500.00 lowers 800.00 to 300.00", pay("r1", 50000, 10) == 30000)
check("same request id stores one payment (double tap)", pay("r1", 50000, 11) == "AlreadySaved"
      and p9.execute("SELECT COUNT(*) FROM customer_ledger WHERE type='PAYMENT'").fetchone()[0] == 1)
check("paying more than owed leaves a negative balance (paid in advance)", pay("r2", 50000, 12) == -20000)
check("balance query matches the sum of all entries", p9.execute(BAL_SQL, (1,)).fetchone()[0] == -20000)
check("a payment cannot be edited afterwards", "append-only" in str(raises(p9, "UPDATE customer_ledger SET amount_minor=0 WHERE type='PAYMENT'")))
check("a payment cannot be deleted", "append-only" in str(raises(p9, "DELETE FROM customer_ledger WHERE type='PAYMENT'")))
pid = p9.execute("SELECT id FROM customer_ledger WHERE request_id='r1'").fetchone()[0]
check("a payment can be reversed once (reversal restores the amount)",
      raises(p9, "INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,note,reverses_id) VALUES(1,'REVERSAL',50000,20,'wrong customer',?)", (pid,)) is False
      and p9.execute(BAL_SQL, (1,)).fetchone()[0] == 30000)
check("a second reversal of the same payment is refused", raises(p9, "INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time,reverses_id) VALUES(1,'REVERSAL',50000,21,?)", (pid,)) is not False)

print(f"\n{ok} SQLite checks passed")
