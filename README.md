# ELIMU SMS CONNECT — Android source foundation

This is an isolated development branch in the existing SMS release repository. The default branch, published release history, production ELIMU Resource Hub website and production database are not changed by this work.

## Implemented in this branch

- Native Android application with direct SIM-based SMS through Android `SmsManager`; it does not open the phone's messaging app.
- SIM subscription selection, with an explicit manual confirmation before using the designated line `+254707131010`. Android does not reliably expose a SIM's own phone number, so the app cannot independently prove the line identity.
- Internet gateway queue over HTTPS, encrypted local message-body storage, unique work per message, retry handling for selected transient HTTP responses, and a terminal `GATEWAY_UNKNOWN` state after uncertain network outcomes to avoid duplicate sends.
- Per-recipient local records and multipart sent/delivery callbacks. A carrier delivery report is required before a record can be called delivered.
- Recipient normalization, duplicate removal, a 100-recipient cap, contact picker, campaign composer and a required sender confirmation that recipients have consented.
- Supabase administrator sign-in, server-side owner/approved-administrator RPC verification, encrypted access/refresh token storage, session restoration/revalidation, visible signed-in email and sign-out.
- In-app password-reset request and recovery deep-link handling, minimum 10-character password, success/failure messaging, and forced sign-in again after a successful password change.
- Incoming M-Pesa-like SMS candidate detection only. This is not payment verification and cannot activate subscriptions or trigger payment replies.
- JVM unit tests for phone normalization and payment-SMS candidate parsing.

## Build and automated checks

GitHub Actions workflow `.github/workflows/android.yml` runs JVM unit tests, Android lint and debug APK assembly, and uploads reports and the APK artifact. The latest verified run and exact artifact are linked in the project workflow history.

## Mandatory real-device / provider acceptance tests

The build workflow cannot prove external services or hardware behavior. Before production distribution, test on the designated Android 14 phone and with the real configured test services:

1. Install the latest debug APK; verify runtime permissions, active SIM selection, and that the physically selected SIM is the designated `+254707131010` line.
2. Send an explicitly consented test message to an owner-approved test recipient using SIM mode; verify sent callback, handset receipt, delivery callback where supported, multipart behavior, and per-recipient history.
3. Send a consented test message through the test internet gateway; verify authenticated enqueue, provider acceptance, provider message ID, delivery callback and handset receipt. Provider acceptance alone is not delivery.
4. Test no network, timeout, 401/403, 429, server errors, duplicate worker execution and uncertain provider outcomes. Do not automatically resend a `GATEWAY_UNKNOWN` message without provider reconciliation.
5. Verify Supabase Auth email delivery using the actual recovery email provider; open the link on the Android device, change the password, confirm the success message and sign in again. A successful build does not prove email delivery.
6. Confirm the visible signed-in email matches the authenticated account and that revoked/non-admin accounts lose access.
7. Validate the dedicated web portal's exact HTTPS callback URL and SMTP/reset email configuration before deploying it to a separate preview site. The portal directory is not deployed by this Android workflow.
8. Run a controlled security review of backend RLS, owner/admin authorization, gateway callback authentication, CORS and rate limiting. Do not weaken policies or expose service-role credentials.

## Payment security

A payment SMS is untrusted input. M-Pesa candidate parsing only records that an SMS resembles a payment confirmation. Subscription activation must depend on an independently authenticated Safaricom Daraja server callback, verified transaction details and server-side idempotency. Do not infer a payer's phone number from masked SMS content or automatically reply based only on an SMS.

## Security and release boundaries

- Never commit provider credentials, Supabase service-role keys, access tokens, customer phone lists or real payment SMS samples.
- The Android app uses only a Supabase publishable key; privileged actions must remain server-side.
- Keep provider secrets in the test project's secret store.
- This is a debug/test APK, not a production-signed release.
- Do not merge, deploy, publish a release, change production Supabase, or update the public ELIMU website without explicit owner approval.
