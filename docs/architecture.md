# Architecture

## Modules

- **`:core`** — plain Kotlin (JVM). Everything that can be tested without Android: money parsing, ledger math,
  monthly summary, CSV/backup formats, and the whole AI layer (contract, prompts, schema, validation, Gemini and
  Claude providers). Tests run in milliseconds and use MockWebServer for the HTTP providers.
- **`:app`** — Android. Compose UI, ViewModels, Room storage, DataStore settings, Keystore-backed key storage,
  app lock and image preparation. Tests use Robolectric with an in-memory Room database.

## Money

Amounts are `Long` whole Rupiah everywhere; there is no floating point in money paths. A transaction's amount is
always positive and its type (expense, income, transfer) says which way the money moved. Balance adjustments are
marked with `isAdjustment` so they change a wallet's balance without counting as spending or income.

## AI flow

```
text / photo ──► AiProvider.extract ──► JSON (shared schema) ──► Drafts.fromJson ──► review screen ──► Room
                     (Gemini | Claude)                          validate + flag      user fixes/saves
                                                                + learned rules
```

1. The prompt lists today's date, the user's category and wallet names, and Indonesian amount slang.
2. Providers ask for structured JSON (Gemini `responseSchema`, Claude output JSON schema).
3. `Drafts.fromJson` rejects malformed output and flags zero/negative/over-Rp100-juta amounts, unknown categories and
   future dates. A learned merchant rule overrides the AI's category.
4. Nothing is written until the user taps **Simpan semua**; flagged drafts must be edited first. Errors
   (rate limit, bad key, no network, refusal) keep the user's input and show an Indonesian message.

**Ask AI** has no period picker. `AskScope.detect` reads the period from the question on the phone (month
names with or without a year, "bulan lalu", "minggu ini", "kemarin", "3 bulan terakhir"; this month when none is
named). The AI gets that period's rows (none past 300) and `AskScope.history`: one line per month with income,
spending per category and the largest expense. With no transactions at all, the app answers locally.
**Monthly insight** sends only per-category totals. When the user allows it, both also get `PlanBrief.text()`
(budgets, bills, goals, debts without people's names).

**Speed:** thinking models are asked to think lightly. The order is Gemini `thinkingLevel` (minimal for reading,
low for answers), then `thinkingBudget`, then the model default. The step a model accepts is remembered. Claude
runs at low effort. Overloaded servers (5xx) are retried up to 3 times.

## Notifications

`PaymentNotifications.Listener` (a `NotificationListenerService`) only runs when the user turns it on and grants
access. For the apps the user ticked, `NotificationParser` (in `core`, no AI) keeps the amount, direction, other
party and time. The notification text itself is dropped. Drafts wait in the `notif_drafts` table (deduplicated
per app, amount and minute) until the user reviews them.

## Storage and security

- Room database (schema exported in `app/schemas/`, no destructive migrations) for wallets, categories,
  transactions and learned rules. `allowBackup=false`; users back up explicitly to a file they choose.
- API keys: AES-256-GCM with a non-exportable Android Keystore key; only ciphertext is stored (DataStore).
- App lock: `BiometricPrompt` with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`; locks on cold start and after 60 s in the background.
- Inputs from other apps are treated as untrusted. Shared images must be `content://` URIs that another app
  serves, and shared text is capped at 1,000 characters. Notification text is parsed and then dropped.
  CSV export neutralises formula-like text, and backups over 50 MB are refused.
- The API key field uses the password keyboard type, so keyboards do not learn the key.
- All APKs are signed with a committed debug-strength key so updates install over older versions (see `app/build.gradle.kts`).
