# Changelog

## v1.1.1 — 2026-12-14

- Fix: the v1.1 release APK would not install over a CI build ("App not installed"). Its versionCode was 1
  because each workflow numbered its runs from 1. The versionCode is now the commit time in minutes, the
  same for CI and Release builds of a commit, and it always grows.

## v1.1 — 2026-12-14

Planning, notifications and a faster Ask AI.

Security hardening:

- CSV export: text that starts like a spreadsheet formula (`=`, `+`, `-`, `@`) gets a leading apostrophe, so
  Excel and Sheets show it instead of running it. Names can come from notifications or shared text.
- "Bagikan ke Flowcast" only accepts images that another app serves (`content://`). A `file://` path or a URI of
  Flowcast's own provider is ignored, so another app cannot make Flowcast read its own private files.
- The API key field uses the password keyboard type, so the keyboard does not learn or suggest the key.
- Restoring a backup refuses files over 50 MB instead of running out of memory.

Features and fixes:

- Ask AI has no period picker any more. The app reads the period from the question on the phone (month
  names with or without a year, "bulan lalu", "minggu ini", "kemarin", "tahun ini", "3 bulan terakhir"…;
  none named means this month). The AI gets that period's rows (none past 300; the summary has the totals)
  plus one line per month of the whole history: income, spending per category, largest expense.
  The answer shows the period it used, and the button counts the seconds while waiting.
- Gemini 3 models get `thinkingLevel` (minimal for reading receipts, low for answers); Gemini 2.5 falls
  back to `thinkingBudget`, then to the model default. The setting a model accepts is remembered.
- AI answers no longer fail for taking too long:
  - Gemini thinks lightly (512-token budget) for Ask AI, insights and plan helpers, and falls back to the
    model's default when a model rejects the budget.
  - Claude answers at low effort with a 2,048-token cap; one retry instead of two.
  - An overloaded server (5xx) is retried up to 3 times and then reported as "Server AI sedang sibuk".
  - The wait per request is 100 s (was 60 s).
- New app icon (adaptive, with a monochrome layer for themed icons), also used for the reminder notification.
- CI artifact is now `Flowcast` with `Flowcast.apk` inside (was `flowcast-debug-apk` / `app-debug.apk`).
- Fix: "Saran anggaran dari AI" did nothing for new users. It now works from this month's records (projected to a
  full month) until there are full months of data, and shows the AI privacy notice instead of a silent error.
  Same notice for "Jelaskan dengan AI".
- Home: "Tambah cepat" moved to the far right of the round actions.
- **Catat dari notifikasi** (Settings → Catat dari notifikasi, off by default): payment notifications from DANA,
  GoPay, OVO, ShopeePay, LinkAja and the main bank apps are read on the phone (no AI) and wait on Home under
  "Dari notifikasi" with "Tinjau & simpan" or "Abaikan". Promos, OTP codes, balance info and top-ups are ignored;
  the same payment posted twice is kept once. Only amount, direction, the other party's name and time are stored;
  the notification text is not. Choose which apps are read; other apps that post Rupiah amounts are offered.
- **AI knows your plan:** Ask AI and the monthly insight also read budgets, bills, goals and debts (people's names are
  never sent; turn off in Settings → AI → Sertakan rencana). Ask "Amankah beli sepatu 400rb?" works even on a day
  with no transactions.
- **Saran anggaran dari AI** on Rencana: limits per category from your 3-month averages; tick the ones to keep.
- **Jelaskan dengan AI** in the what-if simulator: a plain-language reading of the projection and two tips.
- **New manual entry screen:** colour per type (red expense, lime income, blue transfer), big amount with
  +5rb…+100rb buttons, names you used before as one-tap chips (fills category and wallet too), category tiles
  with emoji, wallet chips, "Hari ini / Kemarin / Pilih" dates, and a save button that shows the amount.
- New **Rencana** tab:
  - **Batas aman harian (safe-to-spend):** how much can still be spent today until the next payday (set the
    day on the card; month end if none). Bills due before payday, planned goal savings, money already set
    aside in goals and debts due are held back first; "Lihat rincian" shows the sum. Also on Home.
  - **Anggaran per kategori** with a progress bar that turns amber at 80% and red when over.
  - **Rutin bulanan** (kos, paket data, uang saku…): due items wait under "Menunggu dicatat" on Home and Rencana
    with "Catat" (records the transaction) or "Lewati".
  - **Target tabungan** with deposits/withdrawals and an **ETA** from your actual saving pace, plus the monthly
    amount needed for a deadline.
  - **Utang & piutang** with due dates; tick to mark settled.
  - **Simulasi "Bagaimana Jika":** e.g. a new Rp1,5jt/month instalment, a one-time cost or extra income, projected
    3/6/12 months from your 3-month average, with a chart and the month the balance would go negative.
- History: **search** across all months (name, detail, category or an amount like `18rb`) and a **calendar**
  view tinted by daily spending; tap a day to list it.
- **Pengingat harian** (Settings → Pengingat, off by default): one notification at the chosen hour if nothing was
  recorded that day, bills are waiting, or a debt is due by tomorrow. Asks for notification permission on Android 13+.
- **Widget** "Flowcast: batas aman": today's safe-to-spend with "Tambah cepat" and "Catat" buttons. Amounts are
  hidden on the widget when balances are hidden or the app lock is on.
- **Bagikan ke Flowcast**: share a receipt photo, a screenshot or a line of text from another app; it opens Quick
  add ready to send.
- Backup format v2 includes plans; v1 backups still restore. The database upgrades in place (no data loss).
- Home without duplicate buttons: the eye button hides or shows all amounts ("Rp•••••"), the lime button on the
  balance card opens Transfer; "Tanya AI" stays in the round actions.
- Manual entry: the old "Toko/tempat" field is now the transaction's name ("Pengeluaran"/"Pemasukan", what lists
  show), right under the amount; "Catatan" became "Detail (opsional)". Quick add fills the name the same way.
- Tapping a transaction opens a read-only "Rincian transaksi" page; "Ubah" and "Hapus" (with confirmation) are
  separate buttons.
- Archived wallets are listed under "Diarsipkan" on the Wallets tab with a "Keluarkan" button.
- Clearer layout in both themes: darker page background, outlined cards and buttons, black blocks get an edge in
  dark mode.
- Quick add replaces "Foto/AI" on Home: short notes like "beli makan 5k" or "parkir 7k pakai dana" are read on the
  phone with no AI call and no internet; photos and harder sentences still go to the AI. Example chips on the screen.
- AI photo reading is faster (Gemini thinking turned off for reading, with a fallback for models that need it).
- A slow AI answer now says "AI terlalu lama menjawab" instead of the wrong "Tidak ada koneksi internet";
  shorter wait (60 s), a proper small spinner and a "Batal" button.
- Your nickname: asked on the welcome screen, editable from the Home avatar or Settings → Profil; the avatar shows
  its first letter and Home says "Halo, <nama>".
- New look: lime and ink colour theme, black balance card, round quick actions, floating pill navigation,
  welcome screen, report with a six-month income/expense chart, category emoji icons.

## v1.0 — 2026-12

First usable version.

- Manual entry with Indonesian amount formats (`15rb`, `1,5jt`, `15.000`, `goceng`).
- Wallets (cash, DANA, bank), transfers, balance adjustment; monthly history with filters; categories.
- AI entry from free text and from photos (receipts, DANA screenshots) with a review step; flagged drafts block saving.
- Learned category rules per merchant.
- Ask AI about this week, this month or last month; monthly summary with optional AI insight.
- Providers: Google Gemini (free tier, model picked from the live list) and Anthropic Claude (Opus, Sonnet, Haiku).
- API keys encrypted with the Android Keystore; privacy notice before the first AI use.
- CSV export, JSON backup/restore, app lock (biometric or phone PIN).
- Fixed: the entry form no longer shakes while typing (keyboard insets).
