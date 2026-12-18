# OFOQ Bridge Runtime Integration Review

Status: engineering review / not a release approval
Target branch: ofoq-bridge-runtime-v0.1.0
Base application: com.ofoq.app (versionName 1.0.6)
Device target: Samsung Galaxy J7 / Android 8.1 (API 27)

## Verified repository state

- The current app module is the existing `com.ofoq.app` application.
- Its launcher activity is a placeholder chat: sending text appends a fixed acknowledgement ("استلمت رسالتك").
- The current manifest declares only the launcher activity; it does not register the proposed OFOQ accessibility bridge service.
- The successful Actions artifact from run 50202313340 was built from the existing app and is not evidence that Bridge Runtime v0.1.0 was integrated or tested.
- The existing workflow-hardening change is isolated on this branch. Do not merge it into `main` as part of this review.

## Integration blockers to resolve before device installation

1. **Application identity:** DeepSeek's delivered source uses `com.ofoq.bridge`, while the repository app is `com.ofoq.app`. Choose a single-app integration strategy before copying source. Do not silently create a second installable app or change the application ID.
2. **Advisor communication:** the delivered runtime does not yet provide a real authenticated ProviderAdapter connection to ChatGPT/DeepSeek. Manual JSON entry is not equivalent to an external advisor bridge.
3. **Approval and identity:** JSON `from` fields are user-editable data, not proof of advisor identity. Approval must be bound to the exact operation, parameters, scope, and requesting channel.
4. **STOP semantics:** cancellation must stop or safely cancel in-flight work, not merely block later operations. STOP must also have a defined reset/re-arm lifecycle.
5. **Tool result verification:** every accessibility action must report the actual Android action result; do not report success merely because an attempt was made.
6. **Sensitive screen access:** screen reading needs a clear, narrow scope and a specific approval before content is accessed or exposed.
7. **Updates:** placeholder update URL and empty public key mean self-update is not release-ready. Keep update installation disabled until trust material and verification tests exist.
8. **Protocol governance:** use `GENERAL_MANAGER` as the sole manager authority label. Do not accept legacy `PROJECT_OWNER` as an equivalent authority identity.
9. **Compatibility and tests:** verify Gradle/plugin/SDK availability in CI, run unit tests and lint, then inspect the produced APK before any J7 installation.

## Safe implementation sequence

1. Preserve the current app ID, launcher, and `main` branch.
2. Integrate the runtime into the existing app module under a deliberate package mapping, retaining a reversible branch/commit.
3. Add protocol and operation-manager unit tests first, including malformed messages, duplicate idempotency keys, unauthorized identities, approval mismatch, STOP during execution, and failed accessibility actions.
4. Add only the minimum service declarations and user-facing disclosure needed for the approved bridge functions.
5. Build and inspect the APK in CI; verify package ID, min SDK, manifest, and artifact checksum.
6. Only then ask the GENERAL_MANAGER to install and test on the J7. Keep the old installed app until the new build passes.

## Explicit non-goals for this review

- No changes to `main`.
- No merge of the open pull request.
- No deletion or replacement of the currently installed app.
- No claim that the bridge is operational or tested on the phone.
- No enabling of broad unattended device control.
