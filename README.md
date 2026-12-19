# ELIMU SMS CONNECT — Android source foundation

This is a new source-code branch in the existing release repository. The default `main` branch and existing APK release history are unchanged.

## Current implementation
- Native Android Kotlin application scaffold (min SDK 26).
- Direct SMS transmission using Android `SmsManager` and active SIM subscription.
- Runtime permissions for SMS, incoming SMS, contacts and internet.
- Incoming SMS receiver with conservative M-Pesa-format candidate detection.
- Payment candidate detection is deliberately NOT payment verification and does not trigger an automatic customer reply.
- HTTPS-only network posture.

## Important limitations before production
1. The sender number displayed by the app is a configured designation, not proof that Android selected the SIM whose MSISDN is +254707131010. SIM selection and a user-confirmed SIM identity screen must be completed and tested on the actual device.
2. Android's SMS API submission is not carrier delivery confirmation. Sent/delivered PendingIntents and persistent per-recipient audit records remain to be implemented.
3. Contact picker, campaign composer, opt-in/consent controls, offline queue, backend sync, admin dashboard and automated tests remain incomplete.
4. M-Pesa auto-replies are disabled. A trusted Safaricom Daraja C2B confirmation callback and independent payer-number verification are required. A received SMS alone is not proof of payment. C2B V2 may mask the payer MSISDN; never infer it.
5. The app has not yet been built or tested on a physical Android device. Do not distribute as a production APK.

## Build
Open this project in Android Studio with JDK 17 and Android Gradle Plugin 8.7.3. Run unit tests and assembleDebug, then test on the designated Android 14 device with a real SIM only after reviewing permissions and SIM selection.

## Security
Never commit Daraja credentials, Supabase service-role keys, access tokens, customer phone lists or real payment SMS samples. Use a secret manager and authenticated server-side callbacks.
