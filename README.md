# Menmozhi Marketplace Android wrapper

This Android Studio project packages the existing https://retail.menmozhi.com web app in a full-screen Android WebView.

## Build the APK
The GitHub Actions workflow builds a debug APK automatically on pushes to main or when manually started from the Actions tab.

1. Open the repository's **Actions** tab.
2. Select **Build Menmozhi Marketplace APK**.
3. Tap **Run workflow** (or wait for a push-triggered run).
4. When the run completes, download the **menmozhi-marketplace-debug-apk** artifact.

## App details
- App name: Menmozhi Marketplace
- Application ID: com.menmozhi.marketplace
- Website: https://retail.menmozhi.com
- Minimum Android: 6.0 (API 23)

This is a WebView wrapper. Marketplace features, customer accounts, checkout and Virtual Try-On continue to use the existing website and backend.
