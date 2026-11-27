# CIRCLE – Private Communities

**Tagline:** *Your People. Your Private Space.*  
**Creator & Owner:** ABU HURAIRA KHAN

CIRCLE is a native Android private-community social networking application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM**, **Navigation Compose**, and **Firebase** (Authentication, Cloud Firestore, Firebase App Check, and Firebase AI Logic).

---

## 1. Architecture Overview

- **Presentation Layer (`ui/`)**: Jetpack Compose Material 3 screens (`AuthScreen`, `HomeScreen`, `CommunitiesScreen`, `CommunityDetailScreen`, `CreateScreen`, `MessagesScreen`, `PrivateChatDetailScreen`, `ProfileScreen`, `SuperAdminScreen`) with adaptive `NavigationBar` (compact) and `NavigationRail` (medium/expanded screens), custom bundled Google Fonts (`Playfair Display`, `Plus Jakarta Sans`, `JetBrains Mono`), Dark Mode, and 3 classic color palettes (`Classic Navy`, `Royal Emerald`, `Warm Espresso`).
- **State Layer (`ui/viewmodel/`)**: `CircleViewModel` and `SuperAdminViewModel` exposing lifecycle-aware `StateFlow<UiState<T>>` streams with `SharingStarted.WhileSubscribed(5000L)`, reactive `flatMapLatest` selection streams, and clean UID-scoped teardown on sign-out/account switch.
- **Data Layer (`data/repository/` & `data/model/`)**:
  - `UserAndSocialRepository`: User profiles, public directory, bookmarks, blocks, notifications, 1-on-1 private chats, and safety reports/appeals.
  - `CommunityRepository`: Private community creation, SHA-256 hash-verified invitation link & passcode joining, role assignment (1 Owner Admin + max 1 Co-Admin), posts, comments/replies, and real-time community chat.
  - `SuperAdminRepository`: Server-verified global moderation, community governance, global announcements, app controls, and immutable audit logging.
  - `AiImageRepository`: Firebase AI Logic (`Firebase.ai`) image generation supporting `gemini-3-pro-image-preview` (Studio Pro) and `gemini-nano-banana-2.1` (Fast Standard), resolutions `1K` / `2K` / `4K`, and all 8 aspect ratios (`1:1`, `2:3`, `3:2`, `3:4`, `4:3`, `9:16`, `16:9`, `21:9`).
- **Core Utilities (`core/`)**: `AppCheckHelper` (Debug & reCAPTCHA App Check), `CryptoUtils` (SHA-256 key hashing & secure random code generation), `MediaUtils` (Spark-plan JPEG compression & Android `MediaStore` gallery download), `ThemePreferences` (Jetpack DataStore), and `FirestoreErrorHandler`.

---

## 2. Firebase Spark (Free) vs. Blaze (Paid) Compatibility Matrix

CIRCLE is architected to work immediately on the **Firebase no-cost Spark plan** without requiring a personal server, VPS, or automatic billing activation.

| Feature | Firebase Plan | Notes |
| --- | --- | --- |
| Google Sign-In Authentication | **Spark (Free)** | Credential Manager (`GetSignInWithGoogleOption`) + Firebase Auth |
| Private Communities, Feeds, Likes, Comments & Bookmarks | **Spark (Free)** | Cloud Firestore with zero-trust member-only `firestore.rules` |
| SHA-256 Invite Links & Passcode Verification | **Spark (Free)** | Hash-keyed `/accessKeys/{sha256Hash}` lookup — no plain-text passcodes exposed |
| Real-Time Community Chat & 1-to-1 Private Chat | **Spark (Free)** | Firestore snapshot listeners with pagination, replies, reactions, typing & read receipts |
| Photo Sharing, Avatars, Covers & Media Gallery | **Spark (Free)** | Client-side JPEG compression (<= 220–300 KB) stored in Firestore documents |
| Super Admin Dashboard & Immutable Audit Logs | **Spark (Free)** | Server-enforced via `firestore.rules` (`superAdmins/{uid}` / verified owner email) |
| Firebase App Check | **Spark (Free)** | Debug provider in debug builds; reCAPTCHA Enterprise in release builds |
| **CIRCLE AI Art Studio (Gemini Image Generation)** | **Blaze (Paid)** | `gemini-3-pro-image-preview` & `gemini-nano-banana-2.1` via Firebase AI Logic require Blaze billing |
| **Large Video & Raw File Uploads (Firebase Cloud Storage)** | **Blaze (Paid)** | `storage.rules` is included and ready when you upgrade to Blaze and enable Firebase Storage |
| **Background Push Notifications (FCM via Cloud Functions)** | **Blaze (Paid)** | In-app real-time notifications work on Spark; server-triggered FCM fan-out requires Cloud Functions on Blaze |

---

## 3. Firebase Setup & Authentication

1. **Provisioned Project Configuration**:
   - `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` hold the provisioned Firebase project and named Firestore database ID (`R.string.firestore_database_id`).
   - All Firestore calls bind explicitly to `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))`.
2. **Google Sign-In**:
   - Uses Jetpack `CredentialManager` (`GetGoogleIdOption` for silent auto-restore and `GetSignInWithGoogleOption` for explicit login) with `R.string.default_web_client_id`.
   - Secure sign-out clears both Credential Manager state (`ClearCredentialStateRequest`) and Firebase Auth session inside `NonCancellable`.
3. **Optional Email/Password Auth Expansion**:
   - This AI Studio backend provisions Google Sign-In by default. If you export the project to your own Firebase project and want Email/Password registration, login, and password reset, enable the **Email/Password** provider in **Firebase Console → Authentication → Sign-in method**.

---

## 4. Private Community Invitation & Passcode Security

- **Zero Plain-Text Exposure**: Plain passcodes and invite codes are written exclusively to `/communities/{communityId}/secrets/access`, which `firestore.rules` restricts strictly to the community `ownerId` (and Super Admin). Neither non-members nor regular members can read it.
- **SHA-256 Hash Verification**: When a community is created or keys are regenerated, the app computes `SHA-256("INVITE:<CODE>")` and `SHA-256("PASSCODE:<CODE>")` and stores key metadata under `/accessKeys/{keyHash}` with `allow list: if isSuperAdmin()` (non-enumerable) and `allow get: if isSignedIn()`.
- **Joining Flow**: Entering a link (`https://circle.app/invite/CIR-XXXX-XXXX`) or passcode hashes the input client-side, validates `active`, `expiresAt`, and `maxUses` on `/accessKeys/{keyHash}`, and atomically creates membership records in `/communities/{id}/members/{uid}` and `/users/{uid}/memberships/{id}`.

---

## 5. Super Admin Setup & Privacy Architecture

- **Owner / Super Admin**: Server-verified in `firestore.rules` for `ABU HURAIRA KHAN` via `/superAdmins/{uid}` OR verified Firebase Auth email (`ab6413065@gmail.com` with `email_verified == true`).
- **Private Chat Privacy**: `/privateChats/{chatId}` and `/privateChats/{chatId}/messages/{messageId}` restrict `get` and `list` strictly to `request.auth.uid in resource.data.participantUids`. Even the Super Admin cannot browse private 1-on-1 messages unrestrictedly; only user-submitted reports in `/reports` enter the moderation queue.
- **Immutable Audit Logs**: Every Super Admin action writes an append-only document to `/adminAuditLogs` (`allow update, delete: if false`).

---

## 6. Building the Android APK

```bash
# Build Debug APK
gradle :app:assembleDebug

# Build Release APK (requires upload keystore env vars)
KEYSTORE_PATH=/path/to/my-upload-key.jks STORE_PASSWORD=... KEY_PASSWORD=... gradle :app:assembleRelease
```
GitHub Actions CI/CD workflow: `/.github/workflows/android-apk.yml`.
