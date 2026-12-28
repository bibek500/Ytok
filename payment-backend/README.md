# Ytok Secure Payment & Agora Backend

This folder contains a standalone **Firebase Cloud Functions (Node.js 20)** server template so you never place secret keys inside the Android APK.

## Required Environment Variables (Set in Cloud Functions / Secret Manager)
- `ESEWA_ENV` = `SANDBOX` or `LIVE`
- `ESEWA_PRODUCT_CODE` = your eSewa product code (`EPAYTEST` for sandbox)
- `ESEWA_SECRET_KEY` = your eSewa secret key (**server-only**)
- `KHALTI_SECRET_KEY` = your Khalti KPG-2 live/sandbox secret key (**server-only**)
- `AGORA_APP_ID` = your Agora project App ID
- `AGORA_APP_CERTIFICATE` = your Agora App Certificate (**server-only**)
- `PUBLIC_CALLBACK_BASE` = deployed Cloud Function base URL (e.g. `https://asia-south1-gen-lang-client-0672471797.cloudfunctions.net/ytokBackend`)

## Connect to the Ytok Android App
After deploying `ytokBackend`, open **AI Studio → Secrets panel** and set:
- `PAYMENT_BACKEND_BASE_URL` = your deployed `ytokBackend` URL
- `AGORA_APP_ID` = your Agora App ID (public only)
- `ESEWA_PRODUCT_CODE` = your eSewa product code
- `PAYMENT_ENV` = `SANDBOX` or `LIVE`
