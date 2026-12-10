# Changelog

## Unreleased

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
