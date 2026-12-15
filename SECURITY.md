# Security Architecture — Akash Desktop Browser

This document outlines the defense-in-depth controls implemented in **Akash Desktop Browser** (`com.akash.desktopbrowser` / `com.example`).

## 1. WebView & Transport Security
- **File & Content Access Disabled**: `allowFileAccess`, `allowFileAccessFromFileURLs`, `allowUniversalAccessFromFileURLs`, and `allowContentAccess` are disabled on `WebView`. App-owned internal pages (such as `about.html`) are served strictly from `assets/web/` via `WebViewAssetLoader` (`https://appassets.androidplatform.net/`).
- **HTTPS-Only Mode (Enabled by Default)**: Automatically upgrades `http://` navigations to `https://` (excluding `localhost` and `127.0.0.1`), detects failed upgrades, and displays a full-page warning with **Go back** and temporary session-scoped **Continue anyway** options.
- **Mixed Content Blocked by Default**: `MIXED_CONTENT_NEVER_ALLOW` is enforced globally with an explicit per-site **Allow insecure content** override stored in Room `site_controls`.
- **Google Safe Browsing**: Enabled via `WebViewFeature.SAFE_BROWSING_ENABLE` with a custom phishing/malware warning page in `onSafeBrowsingHit`.
- **Strict SSL Error Handling**: `onReceivedSslError` cancels invalid certificate loads by default and shows a full-page certificate warning. An **Advanced: continue anyway** override applies only to the failing host within the active tab session and is never persisted.
- **Scheme Allowlisting**: Blocks `javascript:`, `data:`, `file://`, `vbscript:`, and `blob:` top-level navigations; allows `http`/`https`/`about:home`/`about:blank` and prompts before launching `mailto:`, `tel:`, or `intent:` URIs.
- **Debug Isolation**: `WebView.setWebContentsDebuggingEnabled` is enabled only when `BuildConfig.DEBUG` is `true`.

## 2. Userscript & Extension Sandboxing
- **Origin-Scoped GM_* Bridge**: The `GM_*` JavaScript bridge is injected only on matching URLs (and restricted to top-level/same-origin contexts, never third-party iframes). Every `@JavascriptInterface` call validates a per-tab cryptographic nonce, payload bounds, and active main-frame origin.
- **@connect Domain Enforcement**: `GM_xmlhttpRequest` enforces declared `@connect` directives and prompts the user before allowing unlisted outbound origins.
- **Encrypted Userscript Storage**: `GM_setValue` / `GM_getValue` data is encrypted with Android Keystore `AES/GCM/NoPadding` (256-bit) via `SecureVault`.
- **Safe Remote Updates & Integrity**: Remote `.user.js` scripts and `@require` libraries require `https://` and are capped at 2 MB. Updates are staged for explicit diff review rather than silently overwriting active scripts.
- **Verified Add-on Origin & XPI Checks**: Mozilla Add-ons catalog requests are pinned to `addons.mozilla.org`, and `.xpi` archive inspection verifies `manifest.json` and `META-INF/mozilla.rsa`/`.sf`/`.mf` signature entries.

## 3. Ad-Blocker, Downloads & ZIP Security
- **ReDoS-Resilient Filter Engine**: `AdBlockRuleEngine` rejects catastrophic backtracking patterns (`isSafeRegexPattern`), caps compiled regexes, skips regex evaluation on oversized URLs (`> 2048` chars), requires `https://` for filter subscriptions, enforces a 25 MB streamed limit, rejects HTML error responses, and writes caches atomically.
- **Scoped Downloads & Warnings**: Enforces `http`/`https` downloads, sanitizes filenames (`sanitizeFileName`), uses scoped storage without broad storage permissions, and displays explicit confirmation dialogs for risky executables and `.apk` files.
- **ZIP-Slip & ZIP-Bomb Protection**: `ZipSecurityHelper` rejects path traversal (`..`, absolute paths, Windows drive letters, NUL bytes) and bounds total entry count (`5,000`), single-entry size (`25 MB`), and cumulative uncompressed bytes (`120 MB`).

## 4. Device Privacy, Permissions & Platform Hardening
- **Per-Site Permissions**: Camera, microphone, protected media, and geolocation requests require an explicit in-app per-site prompt (`Allow once`, `Always allow`, `Deny`) backed by Room `site_permissions` before forwarding runtime Android permissions.
- **Incognito & Exit Hygiene**: Closing the last incognito tab wipes WebView storage, cookies, cache, and form data; optional **Clear data on exit** scrubs cookies, cache, storage, form data, and history.
- **Biometric / Credential App Lock & Screen Privacy**: Optional **App Lock** and **Incognito Lock** via AndroidX `BiometricPrompt`, configurable lock timeout, `FLAG_SECURE` when App Lock or Incognito tabs are active, and `filterTouchesWhenObscured = true` (tapjacking protection) on security dialogs and warning overlays.
- **Manifest & Build Hardening**: `android:allowBackup="false"`, restrictive `backup_rules.xml` & `data_extraction_rules.xml`, narrow `FileProvider` `file_paths.xml`, system-CA-only trust anchors (`network_security_config.xml`), R8 minification & resource shrinking in release builds, and debug log stripping via `proguard-rules.pro`.
