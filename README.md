# Flowcast

[![CI](https://github.com/YuuArr/Flowcast/actions/workflows/ci.yml/badge.svg)](https://github.com/YuuArr/Flowcast/actions/workflows/ci.yml)

**An AI-assisted personal finance tracker for Android.** Type spending the way you would say it
(*"bakso 15rb, parkir goceng pakai DANA"*), or snap a receipt or a DANA screenshot. The AI turns it
into transactions that you review before anything is saved. Ask questions about your spending in
plain Indonesian and get a monthly summary. Your data stays on your phone.

> Ringkasan (Bahasa Indonesia) ada di [bawah](#ringkasan-bahasa-indonesia).

<p align="center"><img src="docs/demo.gif" width="300" alt="Flowcast tour: Home, Quick add, manual entry, Ask AI, Plan, what-if, history calendar"></p>
<p align="center"><sub>A tour rendered from the app's own Compose code with the demo user "Rina"; the AI replies are scripted in the test.</sub></p>

## Features

| | |
|---|---|
| **Fast manual entry** | Indonesian amounts: `15000`, `15.000`, `15rb`, `1,5jt`, `goceng`, `ceban` |
| **AI entry from text** | Free text with several transactions in one message; drafts to review |
| **Quick add, offline** | "makan 5k, parkir 7k pakai dana" is read on the phone without the AI; harder sentences go to the AI |
| **AI entry from photos** | Receipts and e-wallet screenshots (DANA), from the gallery or the camera |
| **Learns your categories** | Correct a merchant's category once; next time it is applied automatically |
| **Ask AI** | "Pengeluaran terbesar bulan Januari?": the period is read from the question (month names, "bulan lalu", "minggu ini", "3 bulan terakhir"…) |
| **Monthly summary** | Totals per category, change vs last month, biggest items, optional AI insight |
| **Wallets** | Cash, DANA, bank; transfers; balance adjustment that is not counted as spending |
| **Export and backup** | CSV for Excel/Sheets; JSON backup and restore through the system file picker |
| **App lock** | Fingerprint, face or phone PIN on open and after 1 minute in the background |
| **Safe to spend today** | How much is still safe to spend today until the next payday, after bills, savings goals and debts |
| **Budgets, bills, goals, debts** | Per-category budgets, monthly bills to confirm, savings goals with an ETA from your real pace, debts and loans |
| **What-if simulator** | "What if I take a Rp1,5jt/month instalment?": balance projection for 3/6/12 months |
| **Search and calendar** | Search all transactions (name, detail, `18rb`); month calendar tinted by daily spending |
| **Record from notifications** | Opt-in: DANA/GoPay/OVO/bank payment notifications become drafts to review, read on the phone without AI |
| **AI that knows your plan** | Ask AI and the monthly insight use your budgets and goals; AI budget suggestions; AI explains the what-if |
| **Reminder, widget, share** | Optional daily reminder; home-screen widget with Quick add; share a receipt or text to Flowcast |
| **Choice of AI** | Google Gemini (free tier) or Anthropic Claude (paid), with your own API key |

## Screenshots

Rendered from the app's own code with demo data (`ScreenshotTest`):

| Welcome | Home | Report |
|---|---|---|
| <img src="docs/screenshots/onboarding.png" width="240"> | <img src="docs/screenshots/home.png" width="240"> | <img src="docs/screenshots/summary.png" width="240"> |
| **History** | **Wallets** | **Manual entry** |
| <img src="docs/screenshots/history.png" width="240"> | <img src="docs/screenshots/wallets.png" width="240"> | <img src="docs/screenshots/tx_edit.png" width="240"> |
| **Quick add** | **Quick add: read on the phone** | **Transaction details** |
| <img src="docs/screenshots/entry_empty.png" width="240"> | <img src="docs/screenshots/entry_quick.png" width="240"> | <img src="docs/screenshots/tx_detail.png" width="240"> |
| **Dark mode** | **Archived wallets (dark)** | **Ask AI** |
| <img src="docs/screenshots/home_dark.png" width="240"> | <img src="docs/screenshots/wallets_archived_dark.png" width="240"> | <img src="docs/screenshots/ask.png" width="240"> |

| Home with safe-to-spend | Plan | What-if |
|---|---|---|
| <img src="docs/screenshots/home_plan.png" width="240"> | <img src="docs/screenshots/plan_lower.png" width="240"> | <img src="docs/screenshots/whatif.png" width="240"> |

| History calendar | Manual entry | Manual entry (dark) |
|---|---|---|
| <img src="docs/screenshots/history_calendar.png" width="240"> | <img src="docs/screenshots/tx_edit.png" width="240"> | <img src="docs/screenshots/tx_edit_income_dark.png" width="240"> |

| From notifications | AI budget suggestions | AI explains the what-if |
|---|---|---|
| <img src="docs/screenshots/home_notif.png" width="240"> | <img src="docs/screenshots/plan_ai_budgets.png" width="240"> | <img src="docs/screenshots/whatif_ai.png" width="240"> |

## Install

1. Open the latest [release](https://github.com/YuuArr/Flowcast/releases) on your phone and download the APK (`flowcast-v1.1.1.apk` or newer).
2. Open the file and allow installing from your browser or file manager when Android asks.
3. In **Pengaturan → AI**, paste an API key:
   - Gemini (free): create one at [Google AI Studio](https://aistudio.google.com/apikey), then tap **Muat model**.
   - Claude (paid): create one at the [Anthropic Console](https://console.anthropic.com/).

Every build is signed with the same key, so a newer APK installs over an older one and keeps your data.

## Privacy

- All transactions, wallets and settings are stored only on the phone (Room/SQLite). No account, no analytics, no crash upload.
- Data leaves the phone only when you use an AI feature, and only what that feature needs:
  the text or photo you are recording, the transactions of the period you ask about plus month-by-month totals, or a month's per-category totals for an insight.
- **Gemini free tier:** Google may use content sent on the free tier to improve its models. The app shows this before the first AI use.
  Use paid Gemini or Claude if you do not want that.
- API keys are encrypted with an Android Keystore AES-GCM key and are never logged or included in the app or this repository.
- Reading notifications is off until you turn it on and grant Android's notification access. Only the apps you tick are
  read, on the phone, without AI; the notification text is dropped and only amount, direction, name and time wait for your review.
- AI output is always a draft. Drafts with suspicious amounts, unknown categories or future dates are flagged and cannot be saved until fixed.

## Architecture

```
app/  (Android, Jetpack Compose)
 ├─ ui/        screens + ViewModels (home, plan, history, wallets, entry, ask, summary, settings)
 ├─ notify/    daily reminder (WorkManager), payment-notification listener
 ├─ widget/    home-screen widget
 ├─ data/      Room database, DAOs, repository
 ├─ ai/        builds the provider chosen in Settings
 ├─ security/  app lock (BiometricPrompt), KeyVault (Keystore AES-GCM)
 └─ image/     photo downscaling before upload
core/ (pure Kotlin/JVM, unit-tested without Android)
 ├─ Money      Indonesian amount parsing/formatting (whole Rupiah as Long)
 ├─ Ledger     balances and totals (transfers/adjustments excluded)
 ├─ Summary    monthly summary
 ├─ Planning   budgets, bills, goal ETA, safe-to-spend, what-if projection
 ├─ Reminder   reminder text and timing
 ├─ io/        CSV export, JSON backup
 └─ ai/        provider contract, prompts, JSON schema, draft validation, Gemini + Claude providers
```

```mermaid
flowchart LR
    subgraph Phone["Android phone (all data stays here)"]
        UI["Compose screens<br/>+ ViewModels"] --> Repo["Repository"]
        Repo --> Room[("Room / SQLite")]
        UI --> Core["core (pure Kotlin)<br/>Money · Ledger · Planning<br/>QuickParse · AskScope"]
        Notif["Notification listener<br/>(opt-in, no AI)"] --> Core
        Notif --> Repo
        Keys["KeyVault<br/>Keystore AES-GCM"] --> AI
        Core --> AI["AI layer<br/>prompts · schema · Drafts"]
    end
    AI -- "only what a feature needs" --> Gemini["Google Gemini"]
    AI -- "only what a feature needs" --> Claude["Anthropic Claude"]
    AI --> Review["Draft review screen"] --> Repo
```

More detail: [docs/architecture.md](docs/architecture.md).

## Engineering decisions

- **Money is `Long` whole Rupiah**, never floating point. Indonesian input (`15rb`, `1,5jt`, `goceng`) is parsed in
  `core`, and totals are computed by the app. The AI is told to use those numbers rather than do its own arithmetic.
- **AI output is a draft, never a write.** Replies must match a JSON schema. `Drafts.fromJson` flags odd amounts,
  unknown categories and future dates, and nothing reaches the database until the user saves.
- **Local first, AI second.** Short notes ("parkir 7k pakai dana"), payment notifications and the period in an
  Ask AI question ("bulan Januari", "3 bulan terakhir") are all read on the phone without a network call.
- **Small prompts, quick answers.** Ask AI sends one period's rows plus one summary line per month, instead of the
  whole history. Thinking models get a low thinking level (Gemini 3 `thinkingLevel`, Gemini 2.5 `thinkingBudget`,
  Claude low effort), fall back step by step when a model rejects a setting, and retry when the server is busy.
- **Secrets stay out of the repo and the APK.** API keys are typed into Settings and encrypted with a
  non-exportable Keystore key. Tests check that the key never appears in URLs, errors or `toString()`.
- **Tested without a phone.** `core` runs on the JVM (MockWebServer for the AI providers). The app layer uses
  Robolectric with an in-memory Room database, Room migration tests, and screenshot tests that render the README images.

## Build

Requirements: JDK 21 and the Android SDK (platform 37.1).

```bash
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. CI runs the same command on every push and uploads the APK as the `Flowcast` artifact (`Flowcast.apk`);
publishing a GitHub release attaches a release APK.

## Tech stack

Kotlin 2.5 · Jetpack Compose (Material 3) · Room · DataStore · Navigation Compose · BiometricPrompt · Android Keystore ·
OkHttp (Gemini REST API) · Anthropic Java SDK (Claude) · kotlinx.serialization · JUnit, Robolectric, MockWebServer · GitHub Actions.

## Ringkasan (Bahasa Indonesia)

Flowcast adalah aplikasi Android pencatat keuangan pribadi berbantuan AI. Catat pengeluaran seperti chat
("bakso 15rb, parkir goceng pakai DANA") atau foto struk/screenshot DANA; AI mengubahnya menjadi draf transaksi
yang Anda periksa dulu sebelum disimpan. Ada fitur tanya-jawab ("pengeluaran terbesarku untuk apa?"), ringkasan
bulanan, beberapa dompet, ekspor CSV, cadangan data, dan kunci aplikasi. Semua data tersimpan di HP; yang dikirim
ke AI hanya teks/foto yang sedang dicatat atau transaksi periode yang ditanyakan beserta total per bulan. AI bisa memakai Gemini (gratis)
atau Claude (berbayar) dengan API key milik sendiri.

Tab **Rencana** menghitung *batas aman belanja hari ini* sampai tanggal uang saku berikutnya (setelah tagihan
rutin, target tabungan, dan utang jatuh tempo disisihkan), anggaran per kategori, tagihan bulanan yang tinggal
dikonfirmasi, target tabungan dengan perkiraan tanggal tercapai, utang/piutang, dan simulasi "bagaimana jika"
(misalnya cicilan baru Rp1,5 juta per bulan). Ada juga pencarian dan kalender di Riwayat, pengingat harian,
widget layar utama, "Bagikan ke Flowcast" dari galeri atau aplikasi lain, dan (opsional) catat otomatis dari
notifikasi DANA/GoPay/OVO/bank yang dibaca di HP lalu ditinjau dulu. AI juga bisa membaca rencana untuk menjawab
"amankah aku beli ini?", menyarankan anggaran, dan menjelaskan hasil simulasi.

## Credits

Made by **Yudis Jalu Wicaksono**. [MIT License](LICENSE).
