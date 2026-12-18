# OFOQ Bridge Source Audit — 2026-12-18

Status: source recovered and statically validated; integration and device verification remain pending.
Branch: `ofoq-bridge-source-audit-2026-12-18`
Base: `ofoq-bridge-runtime-v0.1.0`

## Source recovery and integrity

Three Library archives were inspected:

- `OFOQ-Bridge-Source-2026-12-14.zip`
  - SHA-256: `0b6b1fa77fafc5cd3d2ce8fb612ccc9d4154167b29442df63c8cdef4152ada08`
  - Matches the separately stored `.sha256` file exactly.
- `OFOQ-Bridge-0.1.0-source.zip`
  - SHA-256: `9f7c65cafb844aed293f384ef9e1ee35ee8f79edd13ae973a5d2f7b7766b758d`
- `OFOQ-Bridge-DeepSeek-OneShot-Package.zip`
  - SHA-256: `82744bf963345ef1c69bb5c9b73448574882109ac31a0e011b592620ff11b50a`

The OneShot package is the most complete variant inspected: it contains the app source, protocol schema, validation script, CI workflow, and implementation handoff. Its application namespace and application ID are both `com.ofoq.app`, matching the existing repository app. The earlier review note claiming a `com.ofoq.bridge` package mismatch is therefore outdated for these recovered archives.

## Checks actually run

- `scripts/validate_project.py`: PASS
  - 8 XML resources parsed.
  - 17 tool allowlist entries match protocol payload branches.
  - 11 Activity layout references resolve.
  - Manifest, optional Accessibility service declaration, and SDK baseline are consistent.
- Independent JSON parse: PASS.
- Independent XML parse: PASS.

## Important blockers before APK build/install

1. The OneShot source sets `versionCode = 1`; the existing app line is already at versionCode 7. An upgrade candidate must use a higher versionCode.
2. The OneShot source does not configure the repository's existing debug signing key. A differently signed APK cannot update the installed app in place. Preserve the existing signing identity for the compatible debug upgrade path, or treat it as a separate install after explicit decision.
3. The existing repository workflow uses Gradle 8.9, while this source declares AGP 8.13.2 and requires Gradle 8.13. CI must be aligned before build.
4. This runtime uses manual paste/Android Share and does not establish an authenticated ChatGPT/DeepSeek network channel. A JSON `from` field is not cryptographic advisor authentication; each operation still relies on the manager's in-app review.
5. No dedicated in-flight STOP/cancellation control is implemented for an operation already executing. Do not describe this as a complete STOP-capable runtime until that gap is addressed.
6. The archive's `targetSdk = 36` and compile SDK 36 have not been built or exercised on the J7. Compatibility must be established by CI and then a real API 27 device test.

## Verification limits

This environment has neither Gradle nor an Android SDK installation. Therefore no Gradle build, APK inspection, installation, or Samsung Galaxy J7 test has been performed. The source audit does not authorize deleting or replacing the currently installed app.

## Next engineering sequence

1. Import the audited OneShot source into a new integration branch while preserving `applicationId = com.ofoq.app` and the existing `main` branch.
2. Reconcile versionCode and debug signing identity; align CI with Gradle 8.13 / AGP 8.13.2 / JDK 17 / SDK 36.
3. Add or resolve STOP semantics and test approval/idempotency/error paths.
4. Run GitHub Actions; inspect the produced APK's package, version, SDK, manifest, and signing certificate.
5. Only after CI passes, request a controlled installation test on the Samsung Galaxy J7. Keep the existing installed build until the replacement is verified.

No changes were made to `main`, and no APK installation is claimed.
