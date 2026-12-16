# FinSync Flutter Client

Cross-platform Material 3 client for FinSync aligned with the **Soft Liquid / Pearl Chrome** design language and all PA4/PA5 backend APIs.

## Prerequisites

- **Flutter SDK >= 3.22** (Dart `>=3.4.0`)
- Running FinSync backend on port `8080` (`context-path: /api`)

## Setup & Run

```bash
cd src/mobile/flutter
flutter pub get

# Android Emulator (10.0.2.2 maps to host localhost)
flutter run --dart-define=FINSYNC_API_BASE_URL=http://10.0.2.2:8080/api/

# iOS Simulator / macOS Desktop
flutter run --dart-define=FINSYNC_API_BASE_URL=http://localhost:8080/api/
```

## Run Tests

```bash
cd src/mobile/flutter
flutter test
```

> **Note:** All monetary edits require manual confirmation. Bank notification parsing creates an unconfirmed draft via `/v1/notifications/parse-bank-alert` without storing raw SMS text on the server.
