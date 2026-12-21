"""Stage 11 SQL check: the two new LedgerSql constants (payment receipt number, payment lookup) run against the
REAL schema v1..v6 in SQLite (Python sqlite3, not through the app). Reuses tools/reports_sql_check.py helpers.
Usage: python3 tools/documents_sql_check.py   (from the project root)"""
import re, sys, pathlib, io, contextlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
with contextlib.redirect_stdout(io.StringIO()):
    pass
import importlib.util
spec = importlib.util.spec_from_file_location("rsc", pathlib.Path(__file__).resolve().parent / "reports_sql_check.py")
src = (pathlib.Path(__file__).resolve().parent / "reports_sql_check.py").read_text()
src = src[:src.index("passed = 0")]          # only the helpers, not the Stage 10 checks
ns = {"__file__": str(pathlib.Path(__file__).resolve().parent / "reports_sql_check.py")}
exec(compile(src, "reports_sql_check_helpers", "exec"), ns)
ROOT = ns["ROOT"]
text = (ROOT / "LedgerSchema.kt").read_text()
sql = dict(re.findall(r'const val (\w+) =\s*"((?:[^"\\]|\\.)*)"', text))
COUNT, ENTRY = sql["COUNT_PAYMENTS_UPTO"], sql["SELECT_ENTRY_CUSTOMER"]

db = ns["fresh"](6)
db.execute("INSERT INTO customers(name,phone,address,notes,opening_balance_minor,archived,created_at,updated_at) VALUES('A','1',NULL,NULL,0,0,1,1)")
db.execute("INSERT INTO customers(name,phone,address,notes,opening_balance_minor,archived,created_at,updated_at) VALUES('B','2',NULL,NULL,0,0,1,1)")
def led(cust, typ, amt, t):
    return db.execute("INSERT INTO customer_ledger(customer_id,type,amount_minor,entry_time) VALUES(?,?,?,?)", (cust, typ, amt, t)).lastrowid
o1 = led(1, "OPENING", 250000, 1000)
p1 = led(1, "PAYMENT", -100000, 2000)
s1 = led(2, "ADJUSTMENT", 5000, 2500)
p2 = led(2, "PAYMENT", -3000, 3000)
p3 = led(1, "PAYMENT", -50000, 4000)
checks = [
    ("first payment is receipt 1", db.execute(COUNT, (p1,)).fetchone()[0] == 1),
    ("second payment (other customer) is receipt 2", db.execute(COUNT, (p2,)).fetchone()[0] == 2),
    ("third payment is receipt 3", db.execute(COUNT, (p3,)).fetchone()[0] == 3),
    ("non-payment rows are not counted", db.execute(COUNT, (s1,)).fetchone()[0] == 1),
    ("payment lookup returns its customer", db.execute(ENTRY, (p2,)).fetchone()[0] == 2),
    ("opening/adjustment rows are not payments", db.execute(ENTRY, (o1,)).fetchone() is None and db.execute(ENTRY, (s1,)).fetchone() is None),
    ("unknown id is not a payment", db.execute(ENTRY, (999,)).fetchone() is None),
]
# receipt numbers never change when later rows are added (the ledger is append-only)
before = db.execute(COUNT, (p1,)).fetchone()[0]
led(1, "PAYMENT", -1, 5000)
checks.append(("earlier receipt number is stable after new payments", db.execute(COUNT, (p1,)).fetchone()[0] == before))
try:
    db.execute("DELETE FROM customer_ledger WHERE id=?", (p1,)); stable = False
except Exception:
    stable = True
checks.append(("payments cannot be deleted, so numbers cannot shift", stable))
bad = [n for n, ok in checks if not ok]
for n, ok in checks: print(("PASS " if ok else "FAIL ") + n)
print(f"{len(checks) - len(bad)}/{len(checks)} checks passed")
sys.exit(1 if bad else 0)
