# HisabBook – Development Status

## Stage 1: Foundation — CODE WRITTEN, NOT YET BUILT OR RUN
Nothing below has been compiled or tested. Open in Android Studio (or Code on the Go) and run a Gradle sync/build first.

| Item | State |
|---|---|
| Gradle setup (AGP 9.3.1 built-in Kotlin, Compose plugin 2.3.21, KSP 2.3.6, Hilt 2.59.2, Compose BOM 2024.09.00) aligned to the Code on the Go template toolchain | Written, unverified |
| Design tokens (colors, spacing 4dp scale, radii, motion) | Written, unverified |
| Theme engine (Light/Dark/System, DataStore-persisted) | Written, unverified. No UI yet to change it (Stage 2 onboarding + settings) |
| Typography (sizes per spec, tabular numerals) | Written, unverified |
| Inter + Urdu Nastaliq fonts | NOT DONE – font files must be added to res/font and wired in Type.kt |
| Navigation (5-tab bar, prominent New Bill disc, state save/restore) | Written, unverified |
| Screens | Placeholders that say which stage builds them; no fake data |
| Database foundation: **plain Android SQLite (SQLiteOpenHelper), NOT Room** (Shop, AppSettings; v1, explicit migrations list, transaction helper, FK on) | Written, unverified. KNOWN DEVIATION from spec: Room could not be resolved by Code on the Go. Revisit later |
| Gradle wrapper / launcher icon | NOT INCLUDED (generate with Android Studio) |
| Unit / DB / UI tests | None yet |

## Stage 2: Onboarding — CODE WRITTEN, NOT YET BUILT OR RUN
Nothing below has been compiled or tested.

| Item | State |
|---|---|
| Welcome screen | Written, unverified |
| Shop setup (name required, phone optional, validation, Urdu digits accepted) | Written, unverified |
| Currency setup (PKR default; PKR, USD, GBP, SAR, AED, EUR) saved on the shop row | Written, unverified |
| Language setup (English / Urdu), applied immediately incl. RTL, persisted in DataStore | Written, unverified |
| Theme selection (Light / Dark / System), applied immediately, persisted | Written, unverified |
| Onboarding completion = shop row exists; double-tap on Finish creates only one shop | Written, unverified |
| English + Urdu strings for onboarding and bottom navigation | Written. Urdu wording needs native review |
| Unit tests: OnboardingValidationTest (7 tests) | Written, NOT executed |
| Urdu Nastaliq font | Still NOT bundled (system font used); Urdu shaping unverified |
| Settings screen to change language/theme/currency later | NOT DONE (needs a settings screen, planned with later stages) |
| Status-bar icon colour follows the system theme, not the in-app theme | Known minor issue |

## Stage 3: Customer Management — CODE WRITTEN, NOT YET BUILT OR RUN
Nothing below has been compiled or tested. Database version is now 2 (migration 1→2 adds `customers` and `customer_ledger`; existing shop data is preserved).

| Item | State |
|---|---|
| Add customer (name, phone, address, opening balance, notes) | Written, unverified |
| Edit customer (opening balance is read-only after creation by design) | Written, unverified |
| Archive / restore (no deletion; history kept) | Written, unverified |
| Search by name or phone; filters All / Outstanding / Zero balance / Archived; sort by name or balance | Written, unverified |
| Customer profile: balance, credit sales, payments, transaction count, last transaction, contact info | Written, unverified |
| Ledger foundation: append-only `customer_ledger` with running balance; opening balance written in the same transaction as the customer | Written, unverified |
| Duplicate phone number check | Written, unverified |
| Money helper (minor units, parse/format) + MoneyTest (6 tests) | Written, NOT executed |
| English + Urdu strings | Written. Urdu wording needs native review |
| **Profile actions** | "New Udhaar" (Stage 6) and "View Statement" (Stage 7) exist. "Receive Payment" was added in Stage 9 |
| **Date filters on the ledger** | Added in Stage 7 |
| Sales, payments and adjustments writing ledger rows | NOT DONE: Stages 6, 7, 9. Until then only OPENING rows exist |
| Database/UI tests for customers | NOT written yet (Stage 14); no tests executed |

## Stage 4: Product Management — CODE WRITTEN, NOT YET BUILT OR RUN
Nothing below has been compiled or tested (no Kotlin compiler / Android SDK was available when this stage was written). Database version is now 3 (migration 2→3 adds `units`, `categories`, `products`, `product_price_history`; shop and customer data are preserved).

| Item | State |
|---|---|
| Products: add, edit, archive/restore, delete-unused, search (name, barcode, category), category filter chips, archived list | Written, unverified |
| Product fields: name, category, pricing unit, purchase price (optional), selling price, track-stock flag, minimum stock, barcode (unique), optional photo, created/updated dates | Written, unverified |
| Categories: create (inline in the product form or on the Categories screen), rename, delete only when empty | Written, unverified |
| Units: 14 built-in units (mg, g, kg, metric ton, ml, L, piece, dozen, packet, box, bottle, mm, cm, m) stored with an integer factor to a base unit; custom units can be created inline from the unit picker | Written, unverified |
| Pricing: prices are per one unit of the chosen unit (e.g. Rs. 170 / kg); money is Long minor units | Written, unverified |
| Price history: append-only; a row is written when a product is created and whenever selling price, purchase price or pricing unit changes, in the same transaction as the product write; each row keeps the shop currency of that moment | Written, unverified |
| Rule "price change never alters bills": bills do not exist yet (Stage 6); the snapshot columns on sale items are built then. Products only ever write new history rows | By design, verify in Stage 6 |
| Delete unused product: refused when `sale_items` or `stock_movements` contain the product. Those tables do not exist yet, so today every product is deletable; the check starts protecting automatically once the tables are created (Stages 6 and 8). Stage 6 MUST name its column `product_id` | Written, unverified |
| Photos: picked with the system photo picker, scaled to max 1024 px, re-encoded as JPEG into app-private storage; only the file name is stored. Unsaved photos are removed when the form is left | Written, unverified |
| English + Urdu strings (≈75 new, incl. all unit names) | Written. Urdu wording needs native review |
| Unit tests: ProductValidationTest, QuantityTest, BuiltInUnitsTest, ProductEntityTest | Written, NOT executed |

Known gaps and deliberate deviations in Stage 4:
- **Available stock is not stored on the product.** Current stock must come from auditable stock movements, so quantity on hand, stock-in/out and low-stock alerts arrive in Stage 8. Stage 4 stores only `track_stock` and `min_stock_milli`.
- **Coil is not used for photos.** Photos are decoded with BitmapFactory to avoid adding a dependency that Code on the Go may not resolve. Revisit if Coil resolves later.
- **Custom units cannot be edited or archived yet**, and have no conversion factor (they never convert). Conversion for custom units was added in Stage 5.
- **No barcode scanner.** Barcodes are typed manually (a hardware scanner that types into the field works). Camera scanning is not planned in the spec stages.
- Product photos are not included in backups yet (Stage 12 must back up the `product_images` folder together with the database).
- Category and unit pickers use dialogs, not the `CustomBottomSheet` component. `CustomBottomSheet`, `QuantitySelector` and `ReceiptPreview` are still not built (Stages 5, 6, 11).
- Database/UI tests for products are not written (Stage 14); no tests have been executed.

## Stage 5: Measurement Engine — PURE LOGIC COMPILED AND TESTED ON THE JVM; ANDROID UI CODE NOT BUILT
Domain code (`domain/Measurement.kt`) has no Android dependencies, so it WAS compiled with the Kotlin 2.0.21 compiler and its tests WERE executed with JUnit 4 on the JVM. The Gradle/Android build still has not been run (no Android SDK or package network access here), so the UI and database edits below are written but unbuilt.

| Item | State |
|---|---|
| `UnitMath.compatible / compatibleUnits` – only same-dimension convertible units (or the identical unit) interconvert; weight never mixes with volume/length/count; packet/box/bottle and unconverted custom units only match themselves | Compiled, tests executed |
| `UnitMath.convertMilli / isExactConversion` – BigInteger arithmetic, HALF_UP to a thousandth, null on incompatible/negative/overflow | Compiled, tests executed |
| `PriceCalculator.lineTotal` – `rate x qty/1000 x qtyUnit.toBase/rateUnit.toBase`, one HALF_UP rounding to minor units, results `Ok / IncompatibleUnits / InvalidInput / Overflow`; no Float/Double | Compiled, tests executed |
| `CustomUnitDefinition.derive` – "1 sack = 50 kg" gives dimension + integer base factor; rejects non-exact, zero, packaging-reference and oversized definitions | Compiled, tests executed |
| Custom unit creation with optional conversion (picker: "No conversion" or a reference unit chip + amount); DAO writes dimension and `to_base`; no schema change, DB stays v3 | Written, NOT built |
| English + Urdu strings for the new picker text | Written. Urdu wording needs native review |
| `MeasurementTest` (spec cases 1-5, the section-10 examples, rounding, overflow, incompatible dimensions, conversions, custom units) | **Executed: passed.** All 6 non-Android test classes together: 52 tests, 0 failures (Money, Quantity, ProductValidation, BuiltInUnits, ProductEntity, Measurement). `OnboardingValidationTest` was not included in that run |
| Spec test cases 6-10 (payments, historical bills, reversal, duplicate submission) | NOT DONE: they need bills, payments and the database (Stages 6, 7, 9) |

Notes and limits:
- Quantity precision is 3 decimals (thousandths of the selected unit). Finer input (e.g. 0.0005 kg) is rejected by `Quantity.parseMilli`; enter it in grams instead.
- Sub-paisa results round HALF_UP once per line, never per unit.
- Existing custom units created in Stage 4 remain non-convertible; there is no editing of custom units yet.
- Stage 6 must call `PriceCalculator.lineTotal` for every line, store the rate, rate unit, quantity and quantity unit as a snapshot, and use `UnitMath.compatibleUnits` for the unit selector.
- `QuantitySelector` UI component is built with the billing screen in Stage 6.

## Stage 6: Billing — LOGIC TESTED ON THE JVM; DATABASE SCHEMA CHECKED IN SQLITE; ANDROID CODE NOT BUILT
Database version is now 4 (migration 3→4 adds `sales`, `sale_items`, `stock_movements`, and `customer_ledger.sale_id`; existing data preserved).

What was actually run:
- `BillCalculator` (pure Kotlin) compiled with Kotlin 2.0.21 and tested with JUnit on the JVM: **70 tests pass** in total (18 new in `BillCalculatorTest`, including spec cases 6 and 7). The Android UI/DAO code is not part of that run.
- The v4 DDL plus a sample bill insert were executed in SQLite (via Python's sqlite3, **not** through the app's Kotlin code). Confirmed: migration chain applies, a duplicate `request_id` is rejected, a duplicate bill number is rejected, zero totals / overpayment / unknown customer are rejected, a failed bill leaves no rows behind (rollback), and products/bills cannot be deleted while referenced.

| Item | State |
|---|---|
| `BillCalculator`: subtotal, item discounts, whole-bill discount, grand total, paid, remaining, status, cost; validation (empty bill, quantity ≤ 0, negative values, discount > amount, overpayment, credit without customer, zero total, overflow, unit mismatch) | Compiled, tests executed |
| `PaymentMath.remainingAfter` (later payments; spec case 7) | Compiled, tests executed |
| Bill numbers: sequential integer, shown as `HB-00012` | Compiled, tests executed (format only) |
| `SaleDao.save`: recomputes totals itself, then ONE transaction writes the sale, item snapshots, the customer's ledger entry and stock movements; idempotent via `request_id` (double tap or retry stores one bill); rejects archived/missing customers | Written, NOT built or run |
| Snapshots: product name, rate, catalog rate, rate/quantity unit (id, code, name, symbol), quantity, line amounts, purchase price and cost are copied into `sale_items`; no join to the catalog is needed for money | Written, NOT built. The "price change never alters a bill" rule is enforced by this design; it has not been proven by an app-level database test yet |
| New Bill screen: customer picker (shows balance), product picker with search and category chips, quantity + sold-in unit (any compatible unit), per-item discount, per-bill price override (flagged "Price changed"), whole-bill discount, Paid in full / Udhaar / Part payment, live totals, balance-after preview, save with error messages, success card | Written, NOT built |
| Entry points: New Bill tab; "New Udhaar" button on the customer profile (opens bill with that customer, credit mode) | Written, NOT built |
| Ledger: credit part of a bill appears on the customer ledger as "Credit sale" with its bill number | Written, NOT built |
| Stock: sales of products with "track stock" write a negative `SALE` movement in the product's own unit | Written, NOT built |
| English + Urdu strings (about 50) | Written. Urdu wording needs native review |

Accounting rules chosen (please keep for Stages 7-10):
- A bill's ledger row is only the CREDIT part (remaining amount). The part paid at the counter is stored on the sale (`paid_minor`) and is never a customer payment. Reports must add `sales.paid_minor` (cash taken at sale) and Stage 9 payments (collections) to get money received; collections are not sales.
- Whole-bill discounts are stored on the sale, not spread over lines.

Known gaps and deviations in Stage 6:
- **No bill list or bill detail screen yet.** A cash sale without a customer can only be seen in reports (Stage 10); credit bills show in the customer ledger. Receipts: Stage 11.
- Bill reversal and a bill detail screen were added in Stage 7.
- **Negative-stock guard is NOT enforced.** Selling a tracked product always works and records the movement; the "allow negative stock" setting and stock-in screens arrive in Stage 8. Until then tracked stock can only go down.
- **Archived products** can be sold if they are already in the open cart; the picker lists active products only.
- Discounts are amounts, not percentages.
- "Manual price override" is available to whoever uses the app; there is no separate owner authorization until the PIN exists (Stage 12). Overrides are marked on the bill and stored with the catalog rate.
- The open bill (cart) survives tab switches but not process death.
- `QuantitySelector` is a text field plus unit chips inside the item dialog, not a standalone reusable component yet. `CustomBottomSheet` is still not built (dialogs are used).
- Cash Sale / New Udhaar dashboard quick actions come with the dashboard (Stage 10).
- No database or UI tests on the device (Stage 14).

## Stage 7: Customer Ledger — LOGIC TESTED ON THE JVM; SQL CHECKED IN SQLITE; ANDROID UI/DAO CODE NOT BUILT
Database version is now 5 (migration 4→5; existing data preserved, checked by upgrading a v4 database in SQLite).

What was actually run:
- `domain/Ledger.kt` (pure Kotlin) compiled with Kotlin 2.0.21; **89 JUnit tests pass** in total (19 new in `LedgerTest`; `OnboardingValidationTest` is not part of this run).
- `tools/run_ledger_sql_check.sh`: takes the real v1–v5 DDL and the SQL constants used by `LedgerDao` from the Kotlin sources and runs them in SQLite (Python `sqlite3`, **not** through the app): **40 checks pass** — reversal restores the balance (spec case 9), a second reversal changes nothing, a bill price change leaves bill lines untouched (spec case 8), triggers block edits/deletes, failed reversal rolls back, v4→v5 upgrade. Inserts done via `ContentValues` in the DAO are repeated by hand in that script.
- The data layer (`LedgerDao`, `BillDao`, `LedgerRepository`, DB classes) was type-checked with kotlinc against small Android stubs. The Compose screens, Hilt wiring, resources and navigation were **NOT compiled** (no Android SDK / package network here). Expect to fix small compile errors on the first Gradle build.

| Item | State |
|---|---|
| Running balances: every ledger row shows the true balance even when a type filter or date range hides rows | Tested (JVM) |
| Ledger filters (All / Credit sales / Payments / Corrections) and date filters (All time, This month, Last 30 days, This year, Custom range picker) on the customer profile | Logic tested; UI not built |
| Payment history = the "Payments" filter of the ledger. **No payment can be recorded until Stage 9**, so it is empty for now | UI not built |
| Manual adjustment (increase/decrease, amount + required reason), idempotent per form (`request_id`), refused for archived customers | Rules tested; DAO SQL checked; UI not built |
| Bill reversal (one transaction: bill → REVERSED, REVERSAL ledger entry for the credit part, tracked stock returned with `SALE_REVERSAL` movements); reason required; double tap safe | Checked in SQLite; Kotlin DAO type-checked only |
| Reverse a payment ledger entry (generic REVERSAL entry) | SQL checked with a hand-inserted PAYMENT row; Stage 9 must mark its own payment record in the same transaction |
| Customer statement: opening balance, credit sales, payments, adjustments, reversals, running balance, closing balance, any date range | Tested (JVM); screen not built |
| Statement sharing: plain text through the Android share sheet (WhatsApp etc.) | Text builder tested; share code not built. **PDF and image export are Stage 11** |
| Bill detail screen (immutable snapshot, status, totals, Reverse bill) and per-customer bill list; ledger credit-sale rows open the bill | Not built |
| Append-only guarantees in SQLite: triggers block UPDATE/DELETE on ledger rows, bill items, stock movements; bills can only move once to REVERSED and cannot be deleted | Checked in SQLite |
| Profile totals: a reversed credit sale/payment no longer counts in "Total credit sales"/"Total payments" | Checked in SQLite |
| English + Urdu strings (~65) | Written. Urdu wording needs native review |

Known gaps and decisions in Stage 7:
- Reversing a bill cancels only the customer's credit part. Cash the customer paid at the counter is not refunded in the app; reports (Stage 10) must exclude REVERSED sales and handle refunds as the owner decides.
- If a customer paid after the bill and the bill is then reversed, the balance goes negative (shown as "Paid in advance").
- Ledger rows carry no currency column. Safe today (no screen changes the shop currency); it must be added before a currency-change feature exists. Bills keep their own `currency_code`.
- Reversal and adjustment dates are "now"; there is no back-dating.
- Fully paid bills of a named customer have no ledger row (by the Stage 6 design); find them under the customer's "Bills". Cash bills without a customer have no screen until the dashboard/reports (Stage 10).
- Statement periods use the phone's time zone.
- Date range dialog uses Material 3's experimental `DateRangePicker` (opt-in used).
- No receipt/PDF for bills or statements yet (Stage 11). No database/UI tests on a device (Stage 14).

## UI redesign: Customers list + Add Customer ("Warm Obsidian Luxury POS")

**Honesty note:** no Android SDK or emulator is available here. The Compose UI was **NOT compiled or run** and **no screenshots exist** (none were faked). Expect small compile errors on the first Gradle build.

- Palette (dark values from the brief) applied app-wide via `HisabColors`, so every screen changes colour, not only the two redesigned ones. Old indigo/emerald names renamed to accent/success. The **light palette was derived by me** (not supplied); text contrast checked >= 4.66:1.
- Customers screen: header with live count, gradient Add action, search field, horizontally scrollable single-line filter chips (All / Outstanding / Zero Balance / Archived), Name/Balance sort, initials-avatar cards with PKR balance, per-filter empty states.
- Add Customer form: required (name) vs optional sections, live initials avatar, Opening Balance with decimal validation + "too large" error, live ledger-entry preview, Cancel + gradient Save Customer. Edit mode still shows opening balance read-only.
- Floating pill bottom navigation (single-line labels, nav-bar-inset aware); hidden on customer and product forms.
- **Database unchanged.** `CustomerDao.insert` already writes the OPENING ledger entry in the same transaction when opening balance > 0; kept as is. No records, IDs, ViewModels' repositories or balances touched.
- Tested (JVM): `CustomerInputTest` (opening parsing, limits, initials). The domain test run passes (83 tests: Ledger, BillCalculator, Measurement, Money, ProductValidation, Quantity, CustomerInput); 40 SQLite ledger checks still pass.
- Urdu: new strings added (EN and UR counts match); RTL not visually verified.
- Possible inconsistency: customer profile screen may still use the amber `warning` colour for owed amounts while the list uses `highlight`.

## Stage 8: Inventory — LOGIC TESTED ON THE JVM; SQL CHECKED IN SQLITE; ANDROID UI/DAO CODE NOT BUILT
No database migration: Stage 6 already created `stock_movements`. The negative-stock setting is one row in `app_settings` (`allow_negative_stock`, "1"/"0").

| Item | State |
|---|---|
| `StockMath` / `StockMovementType` (domain/Stock.kt): stock status (Out/Low/Ok), manual-entry rules (quantity > 0, unit conversion into the product's unit, adjustment needs a reason, below-zero guard), level from movements in mixed units, cost valuation | Compiled, 11 tests executed |
| `StockDao`: tracked-product levels, history, manual stock in/out/adjustment in ONE transaction (level re-read and rules re-applied inside it), negative-stock setting | Written; its SQL checked in SQLite; Kotlin/Android code NOT built |
| Bill save now refuses a bill that would take tracked stock below zero when the setting is off (lines of the same product are added up first; checked inside the save transaction) | Written, NOT built or run. New issue code `InsufficientStock` |
| Inventory screen: stock value at cost, product / low / out counts, search, All / Low / Out filters, status badges, the negative-stock switch | Written, NOT built |
| Stock history screen: on-hand level, alert level, value, Stock in / Stock out / Adjust buttons, full movement list (bill number links to the bill) | Written, NOT built |
| Stock form: quantity in any compatible unit, adjustment add/remove with required reason, live "stock after" preview, double-tap safe | Written, NOT built |
| Entry points: Products > Inventory chip, product detail > "Stock and history" (tracked products only) | Written, NOT built |
| English + Urdu strings | Written. Urdu wording needs native review |

Decisions and known gaps in Stage 8:
- **Selling below zero is ALLOWED by default** (the behaviour since Stage 6). Switching it off is one tap on the Inventory screen. Products tracked before Stage 8 have only sale movements, so their level is negative until a stock-in is entered; strict mode would refuse their bills until then.
- Stock is always shown in the product's own unit. If a product's unit is later changed to another family (for example kg to packet), old movements cannot be converted: they are not counted and a warning is shown. The product form does not yet block that change.
- Valuation is at purchase price; products without one are counted separately, never guessed. Negative stock is worth nothing.
- Archived products leave the Inventory list, and their stock cannot be changed; the history stays reachable.
- No stock-take (bulk count) screen, no low-stock notification, no stock report yet (reports are Stage 10).
- Manual movements have no request id; double-tap is prevented by the screen (saving flag), not by the database.

## Stage 9: Payments (receive payment from a customer) — LOGIC TESTED ON THE JVM; SQL CHECKED IN SQLITE; ANDROID UI/DAO CODE NOT BUILT
No migration. A payment is a `PAYMENT` row in the existing append-only `customer_ledger`, stored as a NEGATIVE amount (the customer owes less). Reversing a payment already worked since Stage 7 and still does.

| Item | State |
|---|---|
| `PaymentRules` (domain/Payment.kt): amount > 0 with at most 2 decimals, upper limit, optional note (200 max), balance after, advance detection, "full balance" text | Compiled, 7 tests executed |
| `LedgerDao.addPayment`: one transaction; idempotent via `request_id`; refuses missing/archived customers; returns the balance after | Written; its SQL checked in SQLite; Kotlin/Android code NOT built |
| `LedgerRepository.receivePayment`: validates with `PaymentRules`, maps results for the UI | Written, NOT built |
| Receive Payment screen: current balance, amount (PKR input), "Full balance" shortcut, optional note, live "balance after" preview, advance-payment warning, Cancel / Save payment; bottom bar hidden | Written, NOT built |
| Customer profile: "Receive payment" is now the primary button, "New udhaar" is secondary | Written, NOT built |
| Payment shows in the ledger and statement as before; "Reverse" on a payment needs a reason | Existing (Stage 7), SQL re-checked |
| English + Urdu strings | Written. Urdu wording needs native review |

Decisions and known gaps in Stage 9:
- **Overpayment is allowed** and shows as "Paid in advance" (the Stage 7 behaviour for a negative balance). The form warns but does not block.
- **Payment time is "now".** There is no back-dated payment and no payment method (cash / bank / wallet): a method needs a new ledger column, so it was left out. The optional note can carry it for now.
- Payments cannot be recorded for archived customers (the Save button is disabled and the DAO refuses).
- The request id is kept in the screen's saved state, so a retry after the app is killed stores one payment.
- No receipt / share (Stage 11).

## Stage 10: Home Dashboard, Reports & Analytics, customer dates — SQL VERIFIED IN SQLITE (105 checks, run); KOTLIN NOT COMPILED, NO KOTLIN TEST RUN, NO SCREENSHOTS

**What was and was not verified (read this first).** This environment had no Kotlin compiler, Gradle or Android SDK and no network.
- **Run and passing:** `python3 tools/reports_sql_check.py` – 105 checks. It extracts the REAL DDL (v1..v6) and the REAL report SQL from the Kotlin sources and runs them in SQLite: schema upgrade v5 to v6 with data kept, totals, cash/credit split, reversals, payments not counted as sales, outstanding, last udhaar vs last payment, midnight boundaries, date correction (amounts and original timestamps untouched, audit rows, append-only triggers), the changed ledger/bill/customer-list queries, pagination, empty database, and timings on 20,000 bills / 8,000 payments (all under about 70 ms on a desktop; a phone will be slower).
- **Written, NOT compiled, NOT run:** every Kotlin file (domain, DAO, repository, ViewModels, Compose screens) and `ReportsTest.kt` / `CustomerDatesTest.kt`. A static check found balanced brackets, resolvable project imports and existing theme tokens, but that is not a compile. Expect some compile fixes on the first Gradle build.
- **Not done:** no screenshots, no small-screen / dark / light / RTL visual review, no Android instrumented tests, no Room-style integration tests in Kotlin (the Python SQLite harness stands in for them).

| Item | State |
|---|---|
| Schema v6 (`ReportsSchema`): `date_corrections` audit table (append-only triggers), views `v_sales_effective` / `v_ledger_effective`; no existing row changes | SQL verified; Kotlin migration wiring unbuilt |
| Report SQL (`ReportsSql`), DAO (`ReportsDao`), `ReportsRepository` (`DashboardData`, `BusinessReport` plain models reusable for Stage 11 export) | SQL verified; Kotlin unbuilt |
| Domain rules (`Reports.kt`): sales/profit/product/inventory/trend/date-correction logic | Written, unit tests written, NOT run |
| Home dashboard: greeting, shop, date, outstanding card, 6 today cards with like-for-like comparison, quick actions, recent transactions, top outstanding, low stock, empty states | Written, unbuilt |
| Reports: 8 filters + custom range (apply / clear), sales, payments, outstanding, expenses (unavailable), products, customers, inventory, profit, 7 charts (custom Canvas) | Written, unbuilt |
| View-all transactions screen (paginated, 25 per page) | Written, unbuilt |
| Customer dates: last udhaar on list card, profile, ledger, dashboard, reports; last payment separate; "No udhaar yet"; "Date unavailable" | Written, unbuilt |
| Ledger grouped by day, Debit/Credit label, filters Today / Yesterday / This week / This month / Last month / Custom | Written, unbuilt |
| Date correction (bill detail and ledger rows): two-step confirmation, optional reason, old/new date logged, original timestamps kept, reports update | SQL verified; UI unbuilt |
| Placeholder "Built in Stage N" screens for Home and Reports removed | Done |

### Accounting rules used
- Sales = bills not REVERSED, dated by effective date. Cash = `paid_minor`, credit = `remaining_minor`. Payments are never sales. Outstanding = ledger sum per customer, positive balances only (archived customers who still owe are included).
- Gross profit = net sales revenue - cost of goods sold, shown ONLY when every sold line has a recorded cost; otherwise "Incomplete cost data". Net profit is never calculated.
- Whole-bill discounts are not allocated to products, so product gross profit is before them.
- Dashboard comparison = today so far vs the same clock time yesterday; shown only when yesterday had a value.

### Limitations (honest list)
1. **No expense data exists in the app** (no table, no screen). The Expenses card, expense report and expense chart say "Not tracked yet". The "Add Expense" quick action was NOT created because it would be a dead button. This needs its own feature (table + form).
2. **No payment method is stored** (Stage 9 note), so Easypaisa / JazzCash / bank / cash splits are not possible. The report says so instead of inventing a split.
3. **No profile / settings / notification screen exists**, so those header shortcuts are omitted.
4. **No authorization exists yet** (PIN/roles are a later stage). Date correction is therefore available to any user of the app, behind a confirmation. Re-check when roles exist.
5. Stock adjustments are not in the recent-transactions list (only bills, payments, manual ledger adjustments).
6. Time zone is the device time zone (no business time-zone setting exists). Weeks run Monday to Sunday.
7. Range filters use a computed effective date, so range queries scan the table (no useful index exists). Fine at the measured volume; revisit if data grows to hundreds of thousands of bills.
8. The date correction keeps the original time of day and moves only the day; a correction to today is capped at the current time. Stock movement dates are not changed by a bill date correction.
9. Receive Payment on the dashboard asks for a customer first (it is a per-customer screen).
10. Export buttons were not added. PDF/CSV export is a planned Stage 11 item; the report models are ready for it.
11. Urdu wording for all new strings needs native review. Dark/light and RTL layouts are unreviewed.
12. The existing `tools/ledger_sql_check.py` needs Kotlin jars that were not available; it was not re-run. `ledger_sql_check` queries were partly re-tested through the new harness.

### Files
New: `data/db/ReportsSchema.kt`, `ReportsSql.kt`, `ReportsDao.kt`; `data/repo/ReportsRepository.kt`; `domain/Reports.kt`; `ui/home/HomeScreen.kt`, `HomeViewModel.kt`; `ui/reports/ReportsScreen.kt`, `ReportsViewModel.kt` (also holds `TransactionsViewModel`), `TransactionsScreen.kt`; `ui/components/Charts.kt`, `ReportComponents.kt`; `tools/reports_sql_check.py`; tests `ReportsTest.kt`, `CustomerDatesTest.kt`.
Changed: `HisabDatabase.kt` (v6), `LedgerSchema.kt` (statement + profile queries use effective dates), `BillDao.kt`, `CustomerDao.kt`, `CustomerModels.kt`, `domain/Ledger.kt` (new presets), `DateRangeFilter.kt`, `Cards.kt`, `TextFormat.kt`, `LedgerComponents.kt`, `CustomersScreen.kt`, `CustomerProfileScreen.kt`, `CustomerProfileViewModel.kt`, `BillDetailScreen.kt`, `BillDetailViewModel.kt`, `NewBillViewModel.kt`, `HisabBookRoot.kt`, both `strings.xml`. Removed: `ComingSoonScreen.kt`, the `built_in_stage` string.

## Stage 11: PDF receipts, customer statements, preview, sharing, printing — DOCUMENT CORE TESTED ON THE JVM (65 tests, run); SAMPLE PDFs INSPECTED; ANDROID CODE WRITTEN, NOT BUILT, NOT RUN

**Read this first.** No Android SDK, emulator or Maven access exists where this stage was written (same as Stages 5-10). So:
- **Run and passing:** `tools/run_doc_tests.sh` compiles the Android-free document code with Kotlin 2.0.21 and runs **65 JUnit tests** on the JVM (sales receipts, payment receipts, statements incl. 1,500-row pagination, Urdu/English layout, file names, print page sizes). `python3 tools/documents_sql_check.py`: **9/9** checks of the two new SQL constants against the real schema. `python3 tools/reports_sql_check.py` still passes (105/105).
- **Sample PDFs were produced by a JVM REFERENCE renderer, NOT by the app.** `tools/DocSampleMain.kt` lays documents out with the same `DocLayouts` the app uses, then `tools/render_ops_to_pdf.js` prints the draw operations to PDF with Chromium (Inter for English; FreeSerif for Urdu because it is the only Urdu-capable font on that machine). I opened them (page images and `pdftotext`) and checked totals, repeated headers, carried-forward balances, mirrored Urdu columns and page numbers. They are in `samples/`. They prove the layout and numbers; they do **not** prove Android's `PdfDocument` output.
- **Written but NOT compiled, NOT run:** everything that touches Android: `data/docs/DocRenderer.kt`, `DocumentService.kt`, `DocumentOutput.kt`, `DocumentDataRepository.kt`, `ui/docs/*`, the edits to existing screens and navigation, manifest/FileProvider, strings, and `androidTest/DocumentPipelineInstrumentedTest.kt`. Expect small compile fixes on the first Gradle build.

### What was built
| Item | State |
|---|---|
| Layout engine (`domain/docs/DocEngine.kt`): renderer-agnostic pages of text/line/rect ops, word wrap, mirrored RTL tables, repeated headers, footer with "Page x of y" | Compiled, tested |
| Sales receipt (`DocLayouts.saleReceipt`): shop header (hidden if no address/phone), bill + receipt number, customer / walk-in, date, time, status, product table (qty, unit, rate, amount, item discount line), subtotal / discounts / grand total / paid / remaining, thank-you, optional footer, generated time | Compiled, tested; sample PDF inspected |
| Payment receipt: receipt number, customer, date/time, previous balance, amount received, remaining balance, optional note, "not a sale" line, void banner for a reversed payment, "paid in advance" wording | Compiled, tested; sample PDF inspected |
| Balances for payment receipts (`PaymentBalances`): rebuilt from the customer's whole ledger in ledger order, never from the current balance | Compiled, tested |
| Customer statement: header, period, generated time, currency, opening/debits/credits/closing tiles, transaction table (date+time, description, debit, credit, running balance), totals, reconciliation line, legend; reuses Stage 7 `StatementBuilder` and Stage 10 effective dates; fully paid bills of a customer listed as net-zero "Cash Sale" rows | Compiled, tested; 18-page sample inspected |
| Pagination: header repeats, "Balance carried forward" / "brought forward" rows match across pages, closing balance on the last page, nothing dropped (tested to 1,500 rows) | Compiled, tested |
| Integrity guard: a receipt whose lines do not add up to saved totals, or a statement that does not reconcile, throws instead of printing | Compiled, tested |
| Urdu: all document strings in Kotlin (`DocStrings`); amounts, phones, dates in LTR isolates; no string reversed by hand; Arabic-script words and amounts never split in narrow columns | Compiled, tested; **real Android shaping NOT verified** |
| Date filters: the existing Stage 10 `DateRangeFilter` (All time, Today, Yesterday, This week, This month, Last month, This year, Custom) on the statement preview | Written, NOT built |
| Preview screen (`ui/docs`): PDF shown with `PdfRenderer` (page bitmaps cached, rendered off the main thread), pinch/+/- zoom, previous/next page, document title, customer, number, document language switch, Share PDF, Share image, Save, Print | Written, NOT built |
| PDF/PNG output: `PdfDocument` (vector, fonts embedded), PNG per page at 216 dpi, one page in memory at a time | Written, NOT built |
| Sharing: Android share sheet (WhatsApp, Gmail, Bluetooth, Nearby Share...) with `FileProvider` content URIs and a temporary read grant; no raw paths; no "shared" message because the app cannot know | Written, NOT built |
| Saving: system file picker (`CreateDocument`), rename dialog first, no storage permission; Android never overwrites (it adds a number); cancel, no-space and failure messages | Written, NOT built |
| Printing: `PrintDocumentAdapter` re-lays the document out for the chosen paper size and margins | Written, NOT built |
| Entry points: bill detail "Receipt (PDF)", "Receipt (PDF)" on payment rows of the customer ledger, "PDF statement" on the statement screen | Written, NOT built |
| Receipt footer text: stored in the existing `app_settings` table (key `receipt_footer`), edited from the receipt preview | Written, NOT built |
| Cache: documents in `cacheDir/documents`, files older than 24 h removed on every generation | Written, NOT built |
| English + Urdu UI strings (35 each) | Written. Urdu wording needs native review |

### Decisions
- Receipt number = `RC-` + bill number. Payment receipt number = `PR-` + count of payments up to that one (gapless, stable: the ledger is append-only). Statement number = `ST-` customer-period (`ST-0004-20261201-20261219`): a reproducible reference, not a sequential register.
- A statement shows a **negative balance** as "paid in advance" (see legend on the page).
- Item total column shows the amount before the item discount; the discount is a line under the product, so the column adds up to the subtotal.
- Zero discount rows are omitted from receipts.
- Dates use each document's language: English `19 Dec 2026` / `06:16 PM`; Urdu `19/12/2026` / `18:16` (Latin digits). Unknown dates print "Date unavailable".

### Known gaps (honest list)
1. **Urdu font file is not bundled.** Put a Noto Nastaliq Urdu (or Noto Naskh Arabic) font at `app/src/main/assets/fonts/urdu_regular.ttf` (+ optional `urdu_bold.ttf`). Without it the preview shows a warning and Android's system Arabic-script font is used. Nastaliq line height is taken from font metrics but is unverified.
2. **Urdu shaping on Android (StaticLayout into PdfDocument) is untested.** Only the layout (mirroring, alignment, isolates) is verified, via the Chromium reference. Open a generated Urdu PDF in a real viewer before trusting it.
3. **Payment method and payment reference are not stored** (Stage 9), so receipts never show them; the optional note is printed instead. Spec tests "different payment methods" cannot exist until a column is added.
4. **No shop address or logo exists in the database**, so both are hidden. Adding them needs a migration and a settings screen.
5. Receive-payment success does not open the receipt automatically (the new ledger id is not returned to the screen); the receipt is one tap away on the payment row.
6. Statement bills are matched by effective date; a partly paid bill's counter payment appears only in the detail line, not as a separate credit row.
7. Inter is bundled as TrueType converted from the OFL OTF (assets/fonts, ~1.5 MB). The app theme (`Type.kt`) still uses the system font (Stage 1 gap, untouched).
8. Spec items "PDF generation / sharing / printing / save / cancel UI tests" exist only as one instrumented test (PdfDocument -> PdfRenderer round trip, image size, FileProvider URI). Save/cancel, share-sheet and print flows have no automated test; not executed.
9. Memory: pagination builds all page ops in memory (about 35k ops for 5,000 rows) but renders one page at a time; not measured on a device.
10. Statement customer address is printed when stored; the 5,000+ row case has not been timed.

### Files
New: `domain/docs/` (`DocModels.kt`, `DocStrings.kt`, `DocFormat.kt`, `DocEngine.kt`, `DocLayouts.kt`, `StatementTable.kt`, `PaymentBalance.kt`); `data/docs/` (`DocumentDataRepository.kt`, `DocRenderer.kt`, `DocumentService.kt`, `DocumentOutput.kt`); `ui/docs/` (`DocumentViewModel.kt`, `DocumentPreviewScreen.kt`, `PdfPages.kt`); `res/xml/file_paths.xml`; `assets/fonts/inter_*.ttf` + license; tests `app/src/test/.../domain/docs/*` (5 files) and `app/src/androidTest/.../DocumentPipelineInstrumentedTest.kt`; `tools/compile_docs.sh`, `run_doc_tests.sh`, `DocSampleMain.kt`, `render_ops_to_pdf.js`, `documents_sql_check.py`; `samples/*.pdf`.
Changed: `LedgerSchema.kt` (2 read-only SQL constants), `LedgerDao.kt` (2 read methods), `AndroidManifest.xml` (FileProvider), `app/build.gradle.kts` (test runner), `HisabBookRoot.kt`, `BillDetailScreen.kt`, `CustomerProfileScreen.kt`, `LedgerComponents.kt`, `StatementScreen.kt`, both `strings.xml`. No database migration, no financial row written or changed.

## Backdated Transaction Entry — SQL VERIFIED IN SQLITE (75 new checks + 105 + 9 existing, run); KOTLIN NOT COMPILED, NO KOTLIN TEST RUN, NO SCREENSHOTS

**Read this first.** Same environment limits as Stages 5-11: no Kotlin compiler, Gradle, Android SDK or network.
- **Run and passing:** `python3 tools/backdated_sql_check.py` - **75 checks**. It extracts the REAL v1..v7 DDL and the REAL SQL text from the Kotlin sources and runs them in SQLite (Python `sqlite3`, **not** through the app). `python3 tools/reports_sql_check.py` - **105/105** (now runs on the v7 schema; its upgrade check compares only the pre-v7 sales columns because v7 only adds columns). `python3 tools/documents_sql_check.py` - **9/9**.
- **Written, NOT compiled, NOT run:** every Kotlin file below and `BackdatingTest.kt` (30 tests). Static checks only: brackets balance, every `R.string.*` used exists, EN and UR string counts match (619 each), every `when` over `LedgerType` / `LedgerFilter` / `TransactionKind` / `TransactionDisplayType` / `BillIssueCode` was updated. Expect small compile fixes on the first Gradle build (the Material 3 `TimePickerDefaults.colors` parameter names are the likeliest).
- **Not done:** no screenshots, no dark/light/RTL visual review, no instrumented or UI tests. The Python harness repeats by hand the inserts the DAOs do through `ContentValues`, so it proves schema, triggers and queries, not the Kotlin DAO code itself.
- **Deviation from the brief:** the brief says "inspect existing Room entities". The project uses plain Android SQLite (`SQLiteOpenHelper`), not Room (see Stage 1), so there are no Room entities. Schema changes are an explicit migration 6 to 7, as before.

### What was built
| Item | State |
|---|---|
| Schema v7 (`BackdatedSchema.kt`): `customer_ledger` + `created_at`, `is_historical`, `time_known`, `tz_id`, `business_date`, `memo`; `sales` + `is_historical`, `time_known`, `tz_id`, `business_date`. Additive only: no existing row is changed, no table dropped, nothing reset | SQL verified (old rows byte-identical after upgrade) |
| Business date vs entry timestamp: `entry_time` / `sale_time` keep meaning "business moment" (so every report, ledger and statement works unchanged); `created_at` is the real time the record was typed in. Pre-v7 rows have NULL `created_at`; views fall back to `entry_time` | SQL verified |
| "Last updated": the ledger is append-only, so it is derived in `v_ledger_effective.last_updated_at` = latest of entry, date correction, reversal. Views `v_ledger_effective` / `v_sales_effective` were recreated (SQLite expands `l.*` at creation) | SQL verified |
| Integrity triggers (SQLite itself refuses): PREVIOUS/OPENING amount <= 0, PAYMENT >= 0, entry_time <= 0, business date later than the entry moment, PREVIOUS with a bill or without `created_at`, bill dated in the future; `sales_guard_update` recreated so the new sale columns are immutable. Ledger append-only triggers still hold | SQL verified |
| New ledger type `PREVIOUS` ("Previous udhaar"): an old debt. No bill, no items, no stock movement, never sales revenue. Reversible (REVERSAL entry) and date-correctable like a payment | SQL verified; Kotlin unbuilt |
| `domain/Backdating.kt`: `EntryTiming`, `Backdating.resolve` (date + optional time + zone), `HistoricalRules` (previous udhaar / opening / payment validation, confirmation rule, soft duplicate hint), `LedgerOrder` | Written; `BackdatingTest` NOT run. A Python mirror of `resolve` was checked against SQLite (Karachi, DST day, late evening, future, too old) |
| `LedgerDao`: `addPreviousUdhaar`, `addOpeningBalance`, `addPayment(timing)`, `similarExists`; `SaleDao.save(draft.timing)`; `CustomerDao.insert(customer, openingTiming)`. All idempotent through the existing unique `request_id`, all in one transaction | Kotlin unbuilt |
| `LedgerRepository`: re-validates everything with `HistoricalRules` before the DAO (`receivePayment`, `addPreviousUdhaar`, `addOpeningBalance`) | Kotlin unbuilt |
| `TransactionDateField` (premium date field: calendar picker, Today / Yesterday chips, optional time, "historical" hint; future and pre-2000 days not selectable), `HistoricalConfirmDialog`, `HistoricalBadge` | Written, unbuilt |
| Date field on: New Udhaar / New Credit Sale / Cash sale (`NewBillScreen`), Receive Payment, Add Opening Balance, New Customer opening balance, Add Previous Udhaar | Written, unbuilt |
| "Add Previous Udhaar" (customer, amount, original date, optional time, required description, optional note) and "Add Opening Balance" for an existing customer (amount, effective date, optional description): one screen `HistoricalEntryScreen`, route `customer/{id}/historical/{previous|opening}`, buttons on the customer profile | Written, unbuilt |
| Customer ledger: backdated rows sit at their business date; running balances computed over the ordered ledger; "Entered on ..." badge, "Last updated ..." line (only when it differs), date-only rows show no invented time, description + note shown; new filter "Previous & opening" | Order/balances SQL verified; screens unbuilt |
| Statements / PDF: `PREVIOUS` rows ("Previous Udhaar" / Urdu string), counted separately from credit sales; an opening balance dated after an existing entry stays a visible row so balances stay chronological (otherwise folded into the opening figure exactly as before) | Logic written, tests not run |
| Reports: sales and cash figures ignore previous udhaar; payments filter by payment date; outstanding includes it; "last udhaar" includes it; recent-transactions list shows it as its own kind | SQL verified |
| Validation: amount > 0 (UI, repository, DAO, SQLite trigger); invalid / missing / future / pre-2000 date; confirmation dialog for every entry dated before today; `saving` flag + disabled buttons + unique request id (kept across process death) against double submission; soft "similar entry already exists" warning (same customer, type, amount, day) | SQL verified; UI unbuilt |
| English + Urdu strings (49 each) | Written. Urdu wording needs native review |

### Decisions you should know about
1. **Date only = start of that local day**, flagged `time_known = 0`; screens then show the date without a clock time. A date of today without a time stays a normal live entry (time = now). A chosen time must not be later than now.
2. **Time zone:** instants are stored as UTC epoch millis, as everywhere else; the day the user meant is also stored as text (`business_date`) with the zone id (`tz_id`). Screens and reports still use the phone's current zone (the existing app-wide rule), so changing the phone's zone later can move how a date-only entry is *displayed*, never what was recorded.
3. **Ledger order** = business moment, then an opening balance before other entries at the same moment, then save order (id). The extra opening-first tie rule is the only change to the established ordering.
4. **Total balance never depends on dates:** the balance is the plain sum of amounts; a backdated entry changes later running balances only (checked: same entries with swapped dates give the same total).
5. Opening balance for an existing customer is a NEW `OPENING` entry added to the balance. The customer row's `opening_balance_minor` is not touched; there can be several opening entries. It is not reversible (use an adjustment); a previous udhaar is.
6. "Time" is offered on Previous Udhaar, Receive Payment and the bill; opening balances take a date only.

### Known gaps (honest list)
1. The customer report (Reports tab) lists customers by credit sales and payments; a customer with only a previous udhaar in the period is not listed there (their balance, last udhaar and the transactions list do show it).
2. A backdated bill checks stock against the level **now**, not the level on the sale date; its stock movement is dated with the sale date.
3. Stock movements of a bill are not re-dated by the existing date-correction feature (unchanged, Stage 10 note 8).
4. Cash received at the counter on a backdated bill is dated with the bill; there is no separate date for it.
5. Date correction (Stage 10) stays the way to fix a wrong date AFTER saving; it is audited in `date_corrections` and now also moves `last_updated_at`. Backdated entry is for entering the right date the first time.
6. The Statement plain-text share and PDF show "Previous Udhaar" rows; the "Entered on" stamp is on the ledger screen only, not in PDFs.
7. No payment method is stored (Stage 9 gap, unchanged). No authorization/PIN exists yet, so any user can add historical entries behind the confirmation dialog.
8. Date picker uses Material 3 `DatePicker`/`TimePicker` (some experimental APIs, opt-in used). Urdu dates are formatted by `java.time` for the Urdu locale; digit style and RTL layout are unverified on a device.
9. Customer form, receive-payment and bill form state (date chosen) is not kept across process death (only the request id is), matching the existing forms.

### Files
New: `data/db/BackdatedSchema.kt` (also holds `BackdatedSql`), `domain/Backdating.kt`, `ui/components/TransactionDateField.kt`, `ui/customers/HistoricalEntryScreen.kt`, `HistoricalEntryViewModel.kt`, `tools/backdated_sql_check.py`, `app/src/test/.../domain/BackdatingTest.kt`.
Changed: `HisabDatabase.kt` (v7), `LedgerSchema.kt` (ledger query), `LedgerDao.kt`, `CustomerDao.kt`, `SaleDao.kt`, `CustomerModels.kt`, `ReportsSql.kt`, `ReportsDao.kt`, `domain/Ledger.kt`, `domain/Reports.kt`, `domain/BillCalculator.kt` (one issue code), `domain/docs/StatementTable.kt`, `DocStrings.kt`, `data/repo/LedgerRepository.kt`, `ui/billing/NewBillViewModel.kt` + `NewBillScreen.kt`, `ui/customers/ReceivePaymentViewModel.kt` + `ReceivePaymentScreen.kt`, `CustomerFormViewModel.kt` + `CustomerFormScreen.kt`, `CustomerProfileScreen.kt`, `LedgerComponents.kt`, `ui/components/ReportComponents.kt`, `ui/i18n/TextFormat.kt`, `ui/navigation/HisabBookRoot.kt`, both `strings.xml`, `tools/reports_sql_check.py`.
Stage 13 and Stage 14 were not started.

## Next: Stage 12 (not started)

## Audit fix: reports, customer status, expenses, safe deletes — SQL VERIFIED IN SQLITE (76 new + 105 + 75 + 9 re-run); KOTLIN NOT COMPILED, NO KOTLIN TEST RUN

Same environment limits as before (no Kotlin compiler, Gradle, Android SDK). Run: `python3 tools/audit_fix_sql_check.py` (76 checks on the real v1..v8 DDL and real SQL text), plus the three older harnesses (all still pass). The Kotlin below and the new unit tests (`CustomerStatusTest`, `ExpensesAndAuditReportsTest`) are written, NOT compiled, NOT run.

- **Schema v8** (`ExpensesSchema.kt`): `expenses` (void-only, never deleted/edited, business date vs entry time, unique request id) and `stock_movements.reverses_id`. Additive; v7 rows verified byte-identical after upgrade.
- **Customer status**: root cause of "Rs. 440 / No udhaar yet" = the subtitle keyed on the date of the last credit SALE only; an opening balance has none. Status now comes from the ledger balance (`CustomerStatusMath`).
- **Reports**: product names are sale-time snapshots, display units normalised (1500 Gram -> 1.5 Kilogram, rate per shown unit); reversed payments listed apart; inventory separates tracked/untracked and shows "Not available" instead of Rs. 0; real expenses; net profit only when cost data is complete AND expenses exist; outdated "planned for Stage 11" text replaced.
- **Deletes**: customer (only with no history; else explained + archive), product (archive offered when history exists), expense (void with reason), manual stock movement (reverse with reason), bills/payments (existing reversal flows, unchanged).
- Not done: see the final report in the chat (time zone is the device zone, no payment method column, UI not run).

## Report export (PDF + CSV) — SQL VERIFIED IN SQLITE (40 checks), CSV FORMAT VERIFIED BY A PYTHON PORT + LIBREOFFICE (68 checks); KOTLIN NOT COMPILED, NO KOTLIN TEST RUN, PDF LAYOUT NOT EXECUTED

Same environment limits as before: no Kotlin compiler, Gradle or Android SDK, no network, no device. There was also NO database file in the project, so the checks use a synthetic database built from the real v1..v8 schema.

**What was added**
- Reports screen: an Export card under the date filters (Export PDF, Export CSV). The old "not available yet" text and its string were removed. Both exports use the period selected on screen (custom range included); buttons are disabled until the report has loaded.
- PDF: opens the existing document preview (English/Urdu switch, period chips, Save via the system file picker, Share via the share sheet, Print, Share as image). New files: `domain/docs/ReportExport.kt` (data model + CSV), `ReportLayout.kt` (layout + English/Urdu strings), `data/docs/ReportExportService.kt` (data assembly + CSV file). Edited: `DocumentService`, `DocumentViewModel`, `DocumentPreviewScreen`, `DocLayouts` (3 helpers made `internal`), `ReportsDao`/`ReportsSql` (two read-only queries), `ReportsScreen`, `ReportsViewModel`, `HisabBookRoot`, both `strings.xml`.
- CSV: one UTF-8 file with a byte-order mark and CRLF lines; 18 fixed columns plus a Section column (REPORT, SUMMARY, WARNING, SALE, PAYMENT, OUTSTANDING, PRODUCT_SALES, EXPENSE_CATEGORY, EXPENSE, INVENTORY_SUMMARY, INVENTORY) so it can be filtered in Excel/Sheets. Dates yyyy-MM-dd, amounts plain decimals, quantity and unit separate. Text cells starting with = + - @ get a leading apostrophe (spreadsheet formula protection). After creation a dialog offers Save to device (CreateDocument) and Share.
- Totals come from the SAME `ReportsRepository.report()` the screen uses. `ReportExportData.verify()` re-adds the listed rows and refuses to write a PDF or CSV whose rows do not match its totals (a bill saved mid-export triggers one reload, then an error).

**Accounting rules enforced:** payments are a separate section and total, never added to sales; reversed bills/payments are listed with status REVERSED but excluded from every total; cost, gross profit and stock value are blank / "Not available" when any sold line (or every priced product) lacks a purchase cost; expenses show "Not recorded" until the first expense exists; net profit is not exported; no export code writes to the database.

**Scope notes:** outstanding balances and inventory are "as of generation", not limited to the period, and both outputs say so. The PDF lists only low/out-of-stock products; the full stock list is in the CSV. The PDF has no sales-by-bill listing (that is in the CSV).

**Run and passing**
- `python3 tools/export_sql_check.py` — 40 checks: the real SALES_DETAIL / PAYMENTS_DETAIL against SALES_SUMMARY / PAYMENTS_SUMMARY, range boundaries (exactly FROM in, FROM-1 ms out, exactly TO out), a re-dated bill, reversed rows, outstanding (archived customers included), expenses incl. voided, and that all tables are identical afterwards.
- `python3 tools/report_csv_check.py` — 68 checks (includes the 40 above): a Python PORT of the Kotlin CSV code (not the Kotlin itself) fed by the real SQL; BOM, CRLF, 18 columns, totals, Urdu/commas/quotes round-trip, formula guard, and a real import into LibreOffice Calc (numbers import as numbers, Urdu intact, no formulas). Two assertions there are weak (one ends in `or True`, the date check only tests non-empty); the adjacent checks cover the same facts.
- Older harnesses still pass: reports 105/105, audit_fix 76/76, documents 9/9.

**Written, NOT compiled, NOT run:** all Kotlin above and `ReportExportTest.kt` (11 tests: CSV format, formula guard, missing-cost rules, reconciliation guard, file names, PDF warnings, 700-row pagination with every row kept, Urdu layout). Expect small compile fixes on the first Gradle build.

**NOT verified:** the PDF has never been rendered (no Android `PdfDocument`, and the Kotlin layout was not ported), so page breaks, table widths and Urdu shaping are unconfirmed; the Urdu font file is still not bundled (see Stage 11 gaps). SAF save and the share sheet were never run on a device. No screenshots. The Urdu report wording needs native review. Phone numbers made only of digits lose a leading zero when Excel opens them (CSV cannot force text).

## Stage 13: Premium UI redesign, icons, Urdu RTL / English LTR — PARTIAL. FOUNDATION DONE, SCREEN-BY-SCREEN REDESIGN NOT DONE. NOTHING COMPILED OR RUN.

**Read this first.** No Kotlin compiler, Gradle, Android SDK or device exists where this was written. Verified only by static checks (brackets balanced in all 133 Kotlin files, all `R.string` refs exist, EN/UR string keys identical at 714, all project imports resolve, all XML well-formed, every `HisabIcons.X` referenced exists, no `HisabText` read outside composition) and by RENDERING the icons and launcher in Chromium. Expect small compile fixes on first Gradle build. No screenshots of the app exist.

| Item | State |
|---|---|
| Palette (exact brief colours, dark + derived light), no purple/indigo | Already in place from the earlier redesign; confirmed, unchanged |
| Icon family: 49 original line icons, 5 line+filled nav pairs, auto-mirrored Back/Forward/Chevron. Source `tools/icon_source.py`, generator `tools/gen_icons.py`, output `ui/icons/HisabIcons.kt` | Rendered and inspected; Kotlin not compiled |
| All 104 Material-icon uses replaced; nav shows filled icon + burnt orange when selected | Written, unbuilt |
| Icons added to real buttons: payment, udhaar, statement, edit, archive, delete, stock, PDF/CSV export, share/save/print, receipt | Written, unbuilt. `PrimaryActionButton`/`SecondaryActionButton` got an optional `icon` |
| 6 icons defined but not used yet: Analytics, DatePicker, Filter, Forward, More, Sort | Honest gap |
| Launcher icon: adaptive (background, foreground, monochrome/themed), round + square, manifest wired. `tools/gen_launcher.py` | Rendered under circle/squircle/square masks; not installed on a device |
| Typography: Inter now actually loaded (was system font); `HisabText` is language-aware (Urdu line height 1.6x, 2.0x with Nastaliq) | Written, unbuilt |
| **Nastaliq font** | **NOT BUNDLED** (no network). Drop Noto Nastaliq Urdu at `assets/fonts/urdu_regular.ttf` (+ optional `urdu_bold.ttf`); UI and PDFs both pick it up. Until then Urdu uses the system Arabic-script font |
| Settings screen (new): language, theme, currency (read-only), shop name/phone, negative-stock switch, categories link; Home header button | Written, unbuilt |
| Status-bar icons now follow the in-app theme | Written, unbuilt |
| Language switch persists (DataStore) and applies live without activity restart | Existing mechanism, now reachable from Settings |
| Database | **No change.** No migration. No data touched |

**Not done** (do not treat as complete): a full re-layout of every screen (dashboard, customers, products, billing, ledger, payments, expenses, inventory, reports); charts restyle; reusable app-bar/dialog/date-picker/empty-state refactor; Units settings section (no unit-management screen exists); currency change (deliberately blocked: ledger rows carry no currency column); payment method (no column); responsive/font-scale/keyboard testing; Urdu native wording review; every functional check in section 13 of the brief; all tests.

### Stage 13, batch 2 (screen redesign started) — static checks only (`python3 tools/static_check.py`: PASS). NOT COMPILED, NOT RUN, no screenshots.

| Screen / component | Change | State |
|---|---|---|
| Shared: `StatusChip`, `CardActionButton` (Chips.kt), `ChoiceTile`, `StepButton` (PosControls.kt) | New reusable components; 48dp targets; status never colour-only | Written, unbuilt |
| Customers list | Status chip, visible Edit and Archive/Restore on every card (archive asks for confirmation), Filter and Sort icons. Delete stays on the profile (its safe-delete check needs history) | Written, unbuilt |
| Products list | Selling price is the prominent orange figure, purchase cost a separate labelled line ("Cost: Rs. X" or "Purchase price not set"), stock tracked / not tracked chip, visible Edit and Archive/Restore. **Does not show live stock quantity or low-stock state on the list**: the list query has no stock levels | Written, unbuilt |
| Billing | Header icon; item cards with inline - / + quantity steppers (step = 1 whole unit; exact values still via the line dialog); Cash / Udhaar / Part-payment icon tiles; sticky checkout bar with live total + Save. Totals, validation and saving logic untouched | Written, unbuilt |
| Ledger entries | Type icon badge, orange debit / green credit amounts and chip, running balance on its own line, receipt / fix-date / reverse as visible icon buttons. Amounts, balances and reversal rules untouched | Written, unbuilt |
| Inventory status | Uses `StatusChip` with Success / Warning / Error icons | Written, unbuilt |
| Icons | 51 now (added Minus, Undo[auto-mirrored]); unused: Analytics, DatePicker, Forward, More | Rendered, unbuilt |

**Still NOT redesigned:** Home dashboard layout, Payments form, Expenses, Reports (charts/cards), product form / detail, customer profile header, dialogs and app bar refactor, date picker styling. Nothing has been checked at small screens, large font scale, or in Urdu RTL on a device.
<<<<<<< HEAD

### Stage 13, batch 3 (remaining screens redesigned) — static checks only (`python3 tools/static_check.py`: PASS). NOT COMPILED, NOT RUN, no screenshots.

| Screen / component | Change | State |
|---|---|---|
| `HisabDialog`, `DialogBody`, `DialogTextButton`, `DestructiveActionButton` (new, `components/Dialogs.kt`, `Buttons.kt`) | One dialog style: rounded card, icon badge, scrollable body, pill buttons; destructive actions red. ConfirmationDialog (new `destructive` flag), ReasonDialog, historical-confirm, time picker, date-correction, adjustment, category, CSV, document save/footer and customer-picker dialogs all use it | Written, unbuilt |
| Date pickers | Full palette (`hisabDatePickerColors`), rounded dialog shape, bold 48dp buttons | Written, unbuilt |
| Shared: `ScreenHeader`, `CardTitle`, `StatTile`, `FormSectionLabel`; `SectionHeader` now has an accent bar | New reusable pieces | Written, unbuilt |
| Home | Quick actions first as 3x2 icon tiles (Expenses added), full-width Today's sales card, stock alerts as chips | Written, unbuilt |
| Payments form | Customer header with status chip, Required/Optional groups, live "after payment" card, sticky save bar | Written, unbuilt |
| Expenses | Summary hero, grouped form, recent categories as chips, icon cards, Void as visible action | Written, unbuilt |
| Reports | Header with period, hero sales card with cash/credit bar and stat tiles (replaces the separate cash-vs-credit chart), titled chart cards, dashed chart guides, export moved to the end | Written, unbuilt |
| Product form / detail | Grouped sections, stock card, bottom action bar; hero card, detail rows, bottom actions | Written, unbuilt |
| Customer profile | Hero card (avatar, name, phone, balance, status, Receive payment / New udhaar), stat tiles, grouped action card | Written, unbuilt |

**Still open:** products list has no live stock quantity (list query has no stock levels); Units settings and payment method (no data support); Nastaliq font file; device checks (RTL, dark/light, small screens, font scale); section 13 functional checks. `ReportsScreen.CashCreditCard` is now unused (kept, harmless).
=======
<<<<<<< HEAD

### Stage 13, batch 3 (remaining screens redesigned) — static checks only (`python3 tools/static_check.py`: PASS). NOT COMPILED, NOT RUN, no screenshots.

| Screen / component | Change | State |
|---|---|---|
| `HisabDialog`, `DialogBody`, `DialogTextButton`, `DestructiveActionButton` (new, `components/Dialogs.kt`, `Buttons.kt`) | One dialog style: rounded card, icon badge, scrollable body, pill buttons; destructive actions red. ConfirmationDialog (new `destructive` flag), ReasonDialog, historical-confirm, time picker, date-correction, adjustment, category, CSV, document save/footer and customer-picker dialogs all use it | Written, unbuilt |
| Date pickers | Full palette (`hisabDatePickerColors`), rounded dialog shape, bold 48dp buttons | Written, unbuilt |
| Shared: `ScreenHeader`, `CardTitle`, `StatTile`, `FormSectionLabel`; `SectionHeader` now has an accent bar | New reusable pieces | Written, unbuilt |
| Home | Quick actions first as 3x2 icon tiles (Expenses added), full-width Today's sales card, stock alerts as chips | Written, unbuilt |
| Payments form | Customer header with status chip, Required/Optional groups, live "after payment" card, sticky save bar | Written, unbuilt |
| Expenses | Summary hero, grouped form, recent categories as chips, icon cards, Void as visible action | Written, unbuilt |
| Reports | Header with period, hero sales card with cash/credit bar and stat tiles (replaces the separate cash-vs-credit chart), titled chart cards, dashed chart guides, export moved to the end | Written, unbuilt |
| Product form / detail | Grouped sections, stock card, bottom action bar; hero card, detail rows, bottom actions | Written, unbuilt |
| Customer profile | Hero card (avatar, name, phone, balance, status, Receive payment / New udhaar), stat tiles, grouped action card | Written, unbuilt |

**Still open:** products list has no live stock quantity (list query has no stock levels); Units settings and payment method (no data support); Nastaliq font file; device checks (RTL, dark/light, small screens, font scale); section 13 functional checks. `ReportsScreen.CashCreditCard` is now unused (kept, harmless).
=======
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
