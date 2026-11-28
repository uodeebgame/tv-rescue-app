# Upload Keystore Setup

Run this in your terminal (PowerShell) to generate the upload keystore for signing the AAB:

```powershell
keytool -genkeypair -v -keystore upload-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

You will be prompted for:
- Keystore password (save this as `KEYSTORE_PASSWORD` secret)
- Key password (save this as `KEY_PASSWORD` secret)
- Distinguished name details (can be defaults)
- Alias name = `upload` (save this as `KEY_ALIAS` secret)

Then encode the keystore for GitHub secrets:

```powershell
# Read the base64-encoded keystore content
[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload-keystore.jks"))
```

Save the output as `KEYSTORE_BASE64` in GitHub repo secrets.

## GitHub Secrets Required

Add these 5 secrets in your GitHub repository (Settings → Secrets and variables → Actions):

| Secret Name | Value Source |
|---|---|
| `KEYSTORE_BASE64` | Base64 output from `upload-keystore.jks` |
| `KEYSTORE_PASSWORD` | The keystore password you entered |
| `KEY_ALIAS` | `upload` (the alias used above) |
| `KEY_PASSWORD` | The key password you entered |
| `PLAY_SERVICE_ACCOUNT_JSON` | Full contents of `play-service-account.json` from Google Cloud |

## Service Account Setup

1. Go to Google Cloud Console → IAM & Admin → Service Accounts
2. Create a service account with "Service Account Admin" + "Service Account User" roles
3. Generate a JSON key → download as `play-service-account.json`
4. Invite the service account email to your Google Play Console account as **Admin** or **Release Manager**

## First Manual Upload (Required)

Before CI/CD can publish via Gradle Play Publisher, you must manually upload the first AAB to Play Console Internal Testing. After that, automated `publishRelease` will work.

```powershell
# Build the AAB locally
./gradlew bundleRelease --no-daemon

# Output: app/build/outputs/bundle/release/app-release.aab
# Upload this to Play Console → Internal Testing → Create new release
```

## .env File for Local Builds

Create `e:\GAMES-2026\egyphs-studio\tv-rescue-app\.env`:

```
ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
PROD_ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
```
