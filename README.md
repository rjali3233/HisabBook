<<<<<<< HEAD
<div align="center">

# 📒 HisabBook

**An offline-first PKR business ledger and credit (udhaar) management app for Android, in English and Urdu.**

[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
![Platform: Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin 2.3.21](https://img.shields.io/badge/Kotlin-2.3.21-7F52FF?logo=kotlin&logoColor=white)
![UI: Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)

</div>

HisabBook helps a shop owner record sales, track who owes what, manage products and stock, and produce receipts and statements. Data is stored in a local SQLite database, and the app declares **no Android permissions**, including internet access.

## 🚦 Project status

**Approximately complete (version 0.1.0). Final testing and polishing remain.**

[`DEVELOPMENT_STATUS.md`](DEVELOPMENT_STATUS.md) is the detailed log. It records that much of the Kotlin code was written without a compiler or device, so its build and on-device verification notes are incomplete. Please test thoroughly before relying on HisabBook for real business records.

> ⚠️ **There is no backup or restore yet**, and Android auto-backup is disabled. Uninstalling the app or clearing its data permanently deletes your ledger.

## ✨ Features

| Area | What is implemented |
|---|---|
| 👥 Customers | Add, edit, archive, search, filter, sort, duplicate phone check |
| 📖 Ledger | Append-only ledger with running balances, payments, reversals, backdated and previous udhaar entries |
| 🧾 Billing | Cash, udhaar and part-payment bills, discounts, walk-in sales |
| 📦 Products | Categories, built-in and custom units, barcode field (typed, no scanner), photos, price history |
| 🏬 Inventory | Stock movements, low and out-of-stock status, negative-stock setting |
| 💸 Expenses | Record expenses and void them with a reason |
| 📊 Reports | Dashboard, date-range reports, charts, PDF and CSV export |
| 🖨️ Documents | PDF receipts and customer statements with preview, share, save and print |
| 🎨 App | Onboarding, settings, light, dark and system themes |

**Currency:** PKR is the default. USD, GBP, SAR, AED and EUR can be chosen during setup. The currency cannot be changed later in the app.

## 🌐 Languages

| Language | Direction |
|---|---|
| English | Left to right |
| اردو (Urdu) | Right to left |

The language can be switched inside the app without restarting it. Generated documents also support both languages.

- Urdu wording still needs review by a native speaker.
- Urdu layout and text shaping need visual testing on real devices.
- No Urdu font is bundled. To use one, add `urdu_regular.ttf` (and optionally `urdu_bold.ttf`) to `app/src/main/assets/fonts/`, along with its license.

## 📸 Screenshots

_Screenshots are coming soon._ Contributions from real builds are welcome (use made-up data only).

Sample PDFs are in [`samples/`](samples/). They come from a desktop reference renderer that shares the app's layout code, **not** from the Android app.

## 🧱 Tech stack

| Component | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose (BOM 2024.09.00), Material 3, Navigation Compose 2.8.0 |
| Dependency injection | Hilt 2.59.2 with KSP 2.3.6 |
| Database | Android SQLite via `SQLiteOpenHelper` (**not Room**), schema version 8 |
| Preferences | DataStore 1.1.1 |
| Build | Android Gradle Plugin 9.3.1, Kotlin DSL |
| Testing | JUnit 4, AndroidX Test |

The repository also contains Python, shell and JavaScript developer tools. They are not part of the app.

## 🏗️ Architecture

A single `app` module following an MVVM style:

```text
Compose screens (ui/)
        ↓
ViewModels
        ↓
Repositories and services (data/repo, data/docs)   ← used by some features
        ↓
DAOs (data/db)                                     ← also used directly by some ViewModels
        ↓
SQLite

domain/  → business rules: money, billing, ledger, stock, reports, document layout
```

Money is stored as whole minor units (`Long`), not floating point. Schema changes are explicit, ordered migrations.

## 📁 Project structure

```text
HisabBook/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── java/com/hisabbook/app/
│       │   │   ├── data/      # db, repo, docs, files, prefs
│       │   │   ├── di/        # Hilt module
│       │   │   ├── domain/    # business logic and document layout
│       │   │   └── ui/        # screens, components, navigation, theme, i18n
│       │   ├── assets/fonts/  # Inter fonts and license
│       │   └── res/           # values (English), values-ur (Urdu)
│       ├── test/              # JVM unit tests
│       └── androidTest/       # instrumented test
├── samples/                   # reference PDFs
├── tools/                     # SQL, CSV, static checks and generators
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── DEVELOPMENT_STATUS.md
```

## 🚀 Build and install

### Requirements

- JDK 17
- Gradle 9.5.0 or newer
- Android SDK Platform 36 and Build Tools 36.0.0
- A device or emulator running Android 8.0 (API 26) or newer

### Command line

The repository does not currently include the Gradle wrapper. With Gradle installed:

```bash
git clone https://github.com/rjali3233/HisabBook.git
cd HisabBook
gradle wrapper --gradle-version 9.5.0
./gradlew assembleDebug
```

Point the build to your Android SDK with `ANDROID_HOME`, or with `sdk.dir` in a `local.properties` file (do not commit it).

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Copy it to your phone and install it, or connect a device and run `./gradlew installDebug`.

### Android Studio

Open the project folder with a version that supports AGP 9.3, let Gradle sync, then run the `app` configuration.

### On-device (Code on the Go)

The Gradle setup includes workarounds for [Code on the Go](https://www.appdevforall.org/), such as declaring Guava explicitly. Open the project, sync, and run. Keep those dependencies unless you have tested their removal there.

**Release builds:** R8 minification is enabled, but no signing configuration is included and release behavior still needs testing.

## 🧪 Testing

```bash
./gradlew testDebugUnitTest          # JVM unit tests
./gradlew connectedDebugAndroidTest  # needs a device or emulator
```

These checks need only Python 3 and run from the project root:

```bash
python3 tools/static_check.py          # not a substitute for compiling
python3 tools/reports_sql_check.py
python3 tools/backdated_sql_check.py
python3 tools/documents_sql_check.py
python3 tools/export_sql_check.py
python3 tools/audit_fix_sql_check.py
python3 tools/report_csv_check.py      # tests a Python port of the CSV logic
```

The SQL checks run the project's schema and queries in desktop SQLite. They do not execute the Kotlin DAO code.

## 🗺️ Roadmap

### ✅ Implemented (verification still pending in places)

- [x] Onboarding, customers, products and units
- [x] Billing, ledger, payments and backdated entries
- [x] Inventory, expenses and reports
- [x] PDF documents and PDF/CSV export
- [x] English and Urdu resources with RTL layout

### 🔧 In progress

- [ ] Full Gradle build, unit test and instrumented test verification
- [ ] Device testing: themes, RTL, small screens, font scaling
- [ ] UI redesign polish
- [ ] Release build and signing

### 💡 Planned / open for contribution

- [ ] Urdu font and native wording review
- [ ] Backup and restore
- [ ] Payment method and reference on payments
- [ ] Shop address and logo on documents
- [ ] Stock quantity on the product list
- [ ] Unit management screen
- [ ] More database and UI tests

## 🤝 Contributing

Contributions are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) first. Never post real customer names, phone numbers or financial records in issues or screenshots.

## 📄 License

HisabBook is released under the [MIT License](LICENSE). You may use, copy, modify, distribute, sublicense and sell it, including commercially, provided the copyright and permission notice stay in copies or substantial portions of the software. It comes **without warranty**, and the authors are not liable for damages, including incorrect or lost business records.

Bundled third-party material keeps its own license. See the [Inter font license](app/src/main/assets/fonts/INTER_LICENSE.txt).
=======
# HisabBook
Offline Urdu &amp; English business ledger and credit management app for Android.
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
