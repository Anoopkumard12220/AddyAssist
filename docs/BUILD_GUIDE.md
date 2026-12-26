# AddyAssist — Build Guide

## 1. Local Commands
```bash
# Backend TypeScript check + HTTP API test suite
npm run typecheck:api && npm run test:api

# Web PWA TypeScript check + production build
npm run typecheck:web && npm run build:web

# Android unit tests + debug APK (JDK 21 required)
./gradlew testDebugUnitTest assembleDebug
```

Expected APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## 2. Automated GitHub Actions Build
Workflow file: [`.github/workflows/android-build.yml`](../.github/workflows/android-build.yml)
- Triggers on `push` to `main`, `pull_request` to `main`, and manual `workflow_dispatch`.
- Job 1 (`web-and-api`): Installs Node 22 deps, typechecks API & Web, runs `npm run test:api`, and runs `npm run build:web`.
- Job 2 (`android-apk`): Sets up Temurin JDK 21 & Gradle, runs `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`, and uploads **`AddyAssist-debug-apk`** artifact (zero API keys required).

### Download the APK from GitHub Actions
1. Open your GitHub repo → **Actions** tab.
2. Select the latest successful **AddyAssist CI** run.
3. Scroll to **Artifacts** → download **`AddyAssist-debug-apk`**.
4. Extract `app-debug.apk` and install on your Android device.

## 3. Changing Backend URL (No Rebuild Required!)
Users configure their deployed Vercel HTTPS URL directly inside Android:
**Settings → Backend & AI providers → Vercel Backend URL**.
