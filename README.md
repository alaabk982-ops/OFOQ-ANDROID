# OFOQ Android

A lightweight, approval-gated Android bridge for an external AI advisor.

**This repository is under a clean rebuild.** The current launcher is still a placeholder and must not be mistaken for an operational advisor bridge.

Read [the clean rebuild baseline](docs/REBUILD-BASELINE.md) before implementing features.

## Core rule

The GENERAL_MANAGER approves every operation. OFOQ executes only the exact approved operation, verifies the result, and reports it. The advisor proposes; OFOQ does not make strategy or act autonomously.

## Target

- Package: `com.ofoq.app`
- Device baseline: Samsung Galaxy J7, Android 8.1 / API 27
- Build: GitHub Actions, JDK 17, Gradle 8.9
