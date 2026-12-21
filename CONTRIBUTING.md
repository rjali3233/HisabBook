# Contributing to HisabBook

Thank you for helping. Bug reports, testing on real devices, Urdu review and code are all welcome.

## Before you start

- Search [existing issues](https://github.com/rjali3233/HisabBook/issues).
- Open an issue before large changes, database changes or new dependencies.
- Use only made-up data. Never share real customer or financial information.

## Setup

1. Fork and clone the repository.
2. Follow [Build and install](README.md#-build-and-install).
3. Create a branch from `main`, such as `fix/receipt-total` or `docs/build-steps`.

## Project rules

**Money and ledger**
- Store money as `Long` minor units. Never use `Float` or `Double` for amounts.
- The ledger is append-only. Correct mistakes with the existing reversal or correction flows.
- Bills keep the prices and names recorded at the time of sale.

**Database**
- The app uses `SQLiteOpenHelper`, not Room.
- For a schema change, add a new migration and bump `VERSION` in `HisabDatabase.kt`. Never edit a released migration or drop user data.

**Offline and privacy**
- Do not add network access, permissions, analytics or ads without prior discussion.

**UI and languages**
- Put UI text in both `values/strings.xml` and `values-ur/strings.xml`.
- Document text for PDFs and exports lives in `domain/docs/`.
- Check RTL, light and dark themes.

**Dependencies**
- Keep the project buildable in Code on the Go. Explain why any new dependency is needed.

## Code style

Follow the official Kotlin style. Keep business rules in `domain/`, and keep changes focused.

## Testing

Run what applies to your change:

```bash
./gradlew assembleDebug testDebugUnitTest
python3 tools/static_check.py
python3 tools/reports_sql_check.py
python3 tools/backdated_sql_check.py
python3 tools/documents_sql_check.py
python3 tools/export_sql_check.py
python3 tools/audit_fix_sql_check.py
python3 tools/report_csv_check.py
```

Add tests for changes to money, ledger, stock or reports.

## Pull requests

Include:

- What changed and why, with any linked issue
- What you tested, on which device and Android version
- What you could not test
- Screenshots for UI changes (English and Urdu where relevant)
- Migration notes for database changes

## Security

Do not post exploit details or private data in a public issue. Open an issue asking for a private contact, without details.

## License

By contributing, you agree that your contribution is licensed under the project's [MIT License](LICENSE).
