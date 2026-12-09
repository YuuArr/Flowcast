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

**Ask AI** sends only the chosen period's rows plus totals the app computed itself, and answers an empty period
locally without calling the AI. **Monthly insight** sends only per-category totals.

## Storage and security

- Room database (schema exported in `app/schemas/`, no destructive migrations) for wallets, categories,
  transactions and learned rules. `allowBackup=false`; users back up explicitly to a file they choose.
- API keys: AES-256-GCM with a non-exportable Android Keystore key; only ciphertext is stored (DataStore).
- App lock: `BiometricPrompt` with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`; locks on cold start and after 60 s in the background.
- All APKs are signed with a committed debug-strength key so updates install over older versions (see `app/build.gradle.kts`).
