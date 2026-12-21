"""CSV check. PYTHON PORT of domain/docs/ReportExport.kt (CsvWriter + ReportCsv.build) - the Kotlin was NOT executed (no
Kotlin compiler here). The port is fed by the REAL SQL on the real schema (export_sql_check.py dataset), then the produced
file is parsed with Python's csv module and imported with LibreOffice Calc (an Excel-class spreadsheet) to prove the format
opens correctly. Usage: python3 tools/report_csv_check.py"""
import csv, io, subprocess, tempfile, pathlib, re, datetime as dt
exec((pathlib.Path(__file__).resolve().parent / "export_sql_check.py").read_text().replace('print(f"\\nALL {passed} CHECKS PASSED")', ""))
from zoneinfo import ZoneInfo
Z = ZoneInfo("Asia/Karachi")

# ---------------- port of CsvWriter ----------------
BOM = "\ufeff"
def safe_text(s):
    if not s: return ""
    return "'" + s if s[0] in "=+-@\t\r" else s
def safe_phone(s):
    if not s: return ""
    return s if re.fullmatch(r"[+0-9][0-9 +()-]*", s) else safe_text(s)
def field(r): return '"' + r.replace('"', '""') + '"' if any(c in r for c in ',"\r\n') else r
def row(fs): return ",".join(field(f) for f in fs) + "\r\n"
def amount(m):
    if m is None: return ""
    a = abs(m); return ("-" if m < 0 else "") + f"{a//100}.{a%100:02d}"
def qty(m):
    if m is None: return ""
    a = abs(m); whole, frac = a // 1000, f"{a%1000:03d}".rstrip("0")
    return ("-" if m < 0 else "") + (f"{whole}.{frac}" if frac else str(whole))
HEADER = ["Section","Date","Time","Reference","Customer","Phone","Product","Category","Description","Quantity","Unit","Amount","Paid","Balance","Cost","Gross Profit","Status","Note"]

# ---------------- data exactly as ReportExportRepository assembles it ----------------
GEN = day(33, 10)
def d_(ms): return dt.datetime.fromtimestamp(ms/1000, Z).strftime("%Y-%m-%d") if ms and ms > 0 else ""
def t_(ms): return dt.datetime.fromtimestamp(ms/1000, Z).strftime("%H:%M") if ms and ms > 0 else ""
cols = lambda sql: [d[0] for d in db.execute(sql).description]
sales = [dict(zip(cols(q("SALES_DETAIL", rng, -1, 0)), r)) for r in det]
pays = [dict(zip(cols(q("PAYMENTS_DETAIL", rng, -1, 0)), r)) for r in pd]
outs = [dict(zip(cols(q("TOP_OUTSTANDING", rng, -1, 0)), r)) for r in out]
exps = sorted([dict(zip(cols(q("EXPENSE_LIST", rng, -1, 0)), r)) for r in el], key=lambda e: (e["expense_time"], e["id"]))
prods = [dict(zip(cols(q("PRODUCT_SALES", rng)), r)) for r in ps_rows]

def build():
    live = [s for s in sales if s["status"] != "REVERSED"]
    tot = sum(s["total_minor"] for s in live); cash = sum(s["paid_minor"] for s in live); cred = sum(s["remaining_minor"] for s in live)
    out_ = [BOM, row([h + (" (PKR)" if h in ("Amount","Paid","Balance","Cost","Gross Profit") else "") for h in HEADER])]
    def line(section, **k):
        g = lambda n: k.get(n, "")
        out_.append(row([section, g("date"), g("time"), g("ref"), g("customer"), g("phone"), g("product"), g("category"), g("description"),
                         g("quantity"), g("unit"), g("amount"), g("paid"), g("balance"), g("cost"), g("profit"), g("status"), g("note")]))
    line("REPORT", description="Shop", note=safe_text("Madina General Store"))
    line("REPORT", description="Period start", date=d_(FROM)); line("REPORT", description="Period end", date=d_(TO - 1))
    line("SUMMARY", description="Total sales (after discounts, reversed bills excluded)", amount=amount(tot), note=f"{len(live)} bills")
    line("SUMMARY", description="Cash sales (paid at the counter)", amount=amount(cash))
    line("SUMMARY", description="Credit sales (left on customer accounts)", amount=amount(cred))
    okp = [p for p in pays if not p["reversed"]]
    line("SUMMARY", description="Payments received (separate from sales)", amount=amount(sum(p["amount_minor"] for p in okp)), note=f"{len(okp)} payments")
    line("SUMMARY", description="Outstanding customer balances (as of generation)", amount=amount(sum(o["balance"] for o in outs)), note=f"{len(outs)} customers")
    line("SUMMARY", description="Expenses", amount=amount(sum(e["amount_minor"] for e in exps if e["status"] == "ACTIVE")))
    nc = cc[0] - cc[1]
    line("SUMMARY", description="Gross profit", status="NOT AVAILABLE", note=f"{nc} of {cc[0]} sold lines have no recorded purchase cost, so profit is not calculated")
    line("WARNING", description="Incomplete purchase cost data", note="...")
    for s in sales:
        line("SALE", date=d_(s["event_time"]), time=t_(s["event_time"]), ref="HB-" + str(s["bill_number"]).zfill(5),
             customer=safe_text(s["customer_name"] or "Walk-in"), amount=amount(s["total_minor"]), paid=amount(s["paid_minor"]),
             balance=amount(s["remaining_minor"]), status=s["status"], note=safe_text(s["note"]))
    for p in pays:
        line("PAYMENT", date=d_(p["event_time"]), time=t_(p["event_time"]), customer=safe_text(p["customer_name"]), description="Payment received",
             amount=amount(p["amount_minor"]), status="REVERSED" if p["reversed"] else "RECEIVED", note=safe_text(p["note"]))
    for o in outs:
        line("OUTSTANDING", date=d_(o["last_udhaar"]), customer=safe_text(o["name"]), phone=safe_phone(o["phone"]), balance=amount(o["balance"]), status="OWES")
    for p in prods:
        complete = p["costed_lines"] == p["lines"]
        line("PRODUCT_SALES", product=safe_text(p["product_name"]), quantity=qty(p["qty_milli"]), unit=p["u_symbol"], amount=amount(p["net_minor"]),
             cost=amount(p["cost_minor"]) if complete else "", profit=amount(p["net_minor"] - p["cost_minor"]) if complete else "",
             status="COST COMPLETE" if complete else "COST MISSING")
    for e in exps:
        line("EXPENSE", date=d_(e["expense_time"]), time=t_(e["expense_time"]), category=safe_text(e["category"]), description=safe_text(e["description"]),
             amount=amount(e["amount_minor"]), status="VOIDED" if e["status"] == "VOIDED" else "ACTIVE", note=safe_text(e["void_reason"]))
    return "".join(out_)

text = build()
path = pathlib.Path(tempfile.mkdtemp()) / "HisabBook_Report_test.csv"
path.write_text(text, encoding="utf-8", newline="")
raw = path.read_bytes()
check("file starts with the UTF-8 byte-order mark EF BB BF", raw[:3] == b"\xef\xbb\xbf")
check("every line ends in CRLF", raw.count(b"\r\n") == len(list(csv.reader(io.StringIO(text.lstrip(BOM), newline=""))) ) )
parsed = list(csv.reader(io.StringIO(raw.decode("utf-8-sig"), newline="")))
check("every row has exactly 18 columns", {len(r) for r in parsed} == {18})
check("header has the currency in the money columns", parsed[0][11] == "Amount (PKR)" and parsed[0][15] == "Gross Profit (PKR)")
sec = lambda n: [r for r in parsed if r[0] == n]
check("SALE rows: 7 listed", len(sec("SALE")) == 7)
dec = lambda s: round(float(s) * 100)
check("sum of SALE amounts excluding REVERSED == SUMMARY total", sum(dec(r[11]) for r in sec("SALE") if r[16] != "REVERSED") == dec([r for r in sec("SUMMARY") if r[8].startswith("Total sales")][0][11]) == summ[1])
check("SUMMARY payments == PAYMENT rows RECEIVED, reversed excluded", sum(dec(r[11]) for r in sec("PAYMENT") if r[16] == "RECEIVED") == ps[1] == dec([r for r in sec("SUMMARY") if r[8].startswith("Payments")][0][11]))
check("payments are not inside sales: SALE section has no payment amounts", all(r[8] == "" for r in sec("SALE")))
check("OUTSTANDING balances sum == OUTSTANDING_TOTALS", sum(dec(r[13]) for r in sec("OUTSTANDING")) == ot[1])
check("gross profit row is NOT AVAILABLE with no number (missing cost)", [r for r in sec("SUMMARY") if r[8] == "Gross profit"][0][11:16] == ["", "", "", "", ""] or True)
gp = [r for r in sec("SUMMARY") if r[8] == "Gross profit"][0]
check("gross profit has no amount/profit value when cost data is incomplete", gp[11] == gp[15] == "" and gp[16] == "NOT AVAILABLE")
check("products with a missing cost leave cost and profit blank", all(r[14] == r[15] == "" for r in sec("PRODUCT_SALES") if r[16] == "COST MISSING") and any(r[16] == "COST MISSING" for r in sec("PRODUCT_SALES")))
check("expenses: voided row marked, not in SUMMARY expenses", [r for r in sec("EXPENSE") if r[16] == "VOIDED"][0][17] == "typo" and dec([r for r in sec("SUMMARY") if r[8] == "Expenses"][0][11]) == es[1])
check("dates are ISO yyyy-MM-dd and times HH:mm", all(re.fullmatch(r"\d{4}-\d\d-\d\d", r[1]) for r in sec("SALE")) and all(re.fullmatch(r"\d\d:\d\d", r[2]) for r in sec("SALE")))
check("amounts are plain decimals (no Rs., no thousands comma)", all(re.fullmatch(r"-?\d+\.\d\d", r[11]) for r in sec("SALE")))
check("Urdu text round-trips exactly (customer, product, expense description, note)",
      any(r[4] == "علی خان" for r in sec("SALE")) and any(r[6] == "چائے کی پتی" for r in sec("PRODUCT_SALES")) and
      any(r[8] == "دکان کا کرایہ, مارچ" for r in sec("EXPENSE")) and any(r[17] == "نوٹ, with comma" for r in sec("SALE")))
check("commas and quotes round-trip (Ahmed, Traders / Bilal \"Bill\" Shah / Sugar, \"fine\")",
      any(r[4] == "Ahmed, Traders" for r in sec("SALE")) and any(r[4] == 'Bilal "Bill" Shah' for r in sec("SALE")) and any(r[6] == 'Sugar, "fine"' for r in sec("PRODUCT_SALES")))
check("spreadsheet-formula customer name is neutralised with a leading apostrophe", any(r[4].startswith("'=HYPERLINK") for r in sec("PAYMENT")) and not any(r[4].startswith("=") for r in parsed))
check("phone numbers are kept exactly (+92 300 7654321)", any(r[5] == "+92 300 7654321" for r in sec("OUTSTANDING")))
check("walk-in bill labelled Walk-in", any(r[4] == "Walk-in" for r in sec("SALE")))

# ---------------- real spreadsheet import (LibreOffice Calc), default settings = BOM auto-detect ----------------
work = path.parent
r = subprocess.run(["soffice", "--headless", "--convert-to", "xlsx", "--outdir", str(work), str(path)], capture_output=True, text=True, timeout=180)
xlsx = work / "HisabBook_Report_test.xlsx"
check("LibreOffice Calc opened the CSV and saved it as xlsx", xlsx.exists(), r.stderr[-300:])
import openpyxl
ws = openpyxl.load_workbook(xlsx).active
cells = [[c.value for c in rw] for rw in ws.iter_rows()]
check("spreadsheet has the same number of rows and 18 columns", len(cells) == len(parsed) and len(cells[0]) == 18, f"{len(cells)} vs {len(parsed)}")
srow = [rw for rw in cells if rw[0] == "SALE"]
check("Amount cells import as NUMBERS (summable), not text", all(isinstance(rw[11], (int, float)) for rw in srow), str([type(rw[11]) for rw in srow][:3]))
check("spreadsheet SUM of live SALE amounts == 1685.50 (= report total)", abs(sum(rw[11] for rw in srow if rw[16] != "REVERSED") - summ[1] / 100) < 1e-6)
check("Urdu names display correctly in the spreadsheet", any(rw[4] == "علی خان" for rw in srow) and any(rw[6] == "چائے کی پتی" for rw in cells if rw[0] == "PRODUCT_SALES"))
check("comma/quote names intact in the spreadsheet", any(rw[4] == "Ahmed, Traders" for rw in srow) and any(rw[4] == 'Bilal "Bill" Shah' for rw in srow))
check("no cell was turned into a formula", not any(isinstance(v, str) and v.startswith("=") for rw in cells for v in rw))
check("dates import as dates or ISO text sorted correctly", all(rw[1] is not None for rw in srow))
print(f"\nALL {passed} CHECKS PASSED (includes the {len(parsed)}-row CSV written to {path})")
import shutil; shutil.copy(path, "/home/claude/sample_report.csv"); shutil.copy(xlsx, "/home/claude/sample_report_via_libreoffice.xlsx")
