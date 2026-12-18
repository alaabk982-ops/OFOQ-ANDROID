# OFOQ — Clean Rebuild Baseline

Status: proposed engineering baseline; not a release and not device-tested.
Authority: GENERAL_MANAGER is the sole final authority. An advisor may propose and review; OFOQ only executes an explicitly approved operation.

## Product definition

OFOQ is a lightweight Android bridge/shield between an external AI advisor and the device. It is not an autonomous brain, a feature-heavy assistant, or unrestricted device-control software. Strategy and reasoning remain with the selected external advisor. OFOQ receives a structured request, presents the exact requested operation for approval, executes only the approved scope, verifies the Android result, and reports it.

## Non-negotiable boundaries

- One active advisor at a time.
- No operation executes without explicit GENERAL_MANAGER approval.
- Approval is bound to the exact operation, parameters, target, and request ID; editing any of them invalidates approval.
- Advisor identity must come from a trusted authenticated channel, never from a user-editable JSON `from` field.
- STOP must cancel or safely interrupt in-flight work where Android permits, block queued work, and require deliberate re-arming.
- No silent screen reading, broad background surveillance, or unattended device control.
- No claims of success without checking the actual Android result.
- Keep logs minimal; do not store full screen contents or sensitive payloads by default.
- Preserve application ID `com.ofoq.app` and compatibility with the Samsung Galaxy J7 / Android 8.1 (API 27).

## Minimal architecture

1. **Advisor boundary** — provider adapter for the one selected advisor; authentication and message validation.
2. **Protocol boundary** — versioned JSON envelope, strict schema validation, unique message/idempotency IDs, expiry, and replay rejection.
3. **Approval gate** — human-readable operation preview; approval token bound to immutable operation data.
4. **Execution bridge** — narrow Android capabilities, each separately permissioned and invoked only after approval.
5. **STOP controller** — queue cancellation, in-flight cancellation where supported, safe state, explicit re-arm.
6. **Verification and receipt** — observed result, failure reason, timestamp, and correlation ID.
7. **Minimal local state** — SQLite or small local persistence only when needed; no unnecessary service or database in the first milestone.

## Rebuild sequence

### M0 — truthful shell
A lightweight Arabic control surface that shows advisor connection state, pending approval, execution state, and STOP state. No simulated advisor replies and no pretend device actions.

### M1 — protocol core
Implement and test message parsing, schema/version checks, idempotency, expiry, trusted sender identity, and operation binding. No Android actions yet.

### M2 — approval and STOP
Implement exact-operation approval, rejection, expiry, queue blocking, cancellation semantics, and re-arm tests.

### M3 — one narrow Android capability
Add one capability only after its permission, user disclosure, approval flow, and result verification are tested. Expand only after GENERAL_MANAGER acceptance.

### M4 — advisor connection
Connect one provider through a documented, authenticated adapter. Never treat pasted JSON or a claimed sender name as authentication.

## Release gates

- CI build succeeds.
- Unit tests cover malformed input, duplicate IDs, replay/expiry, unauthorized sender, approval mismatch, STOP during work, and failed Android actions.
- APK inspection confirms package ID, min SDK, manifest declarations, and artifact checksum.
- Install and test on the J7 only after the above gates pass. Keep the currently installed build until the replacement is verified.

## Current repository findings (2026-12-18)

- The launcher is a placeholder text box that echoes a fixed acknowledgement; it is not an advisor connection.
- The manifest currently declares only the launcher activity; no bridge service is integrated.
- The existing integration review identifies unresolved identity, approval, STOP, verification, screen-access, and update-trust issues.
- A successful build of this placeholder is not evidence that OFOQ bridge functionality works.

## Scope of this cleanup branch

This branch preserves `main`, records the corrected product baseline, removes the committed debug signing keystore from the working branch, and lets CI build this branch. It does not claim to have implemented or tested the runtime.
