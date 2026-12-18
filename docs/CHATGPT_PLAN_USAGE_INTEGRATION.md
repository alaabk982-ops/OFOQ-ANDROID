# ChatGPT plan-usage integration — implementation contract

## Scope
OFOQ remains a lightweight Android bridge. Keep package/application ID `com.ofoq.app`, minSdk 26, and the existing Views UI. Do not add a server, API key, or paid API billing path.

## Required authorization flow
- Use OpenAI's documented Sign in with ChatGPT open-source plan-usage flow.
- First authorization uses the documented dynamic client registration flow; persist the client ID returned by OpenAI, not the bootstrap placeholder.
- Use a fresh state, nonce, and PKCE verifier for every authorization attempt.
- Use the system browser, not an embedded WebView.
- For the local open-source plan-usage flow, receive the callback on a loopback listener bound only to 127.0.0.1; use the same exact redirect URI in authorization and token exchange.
- Request the documented scopes: openid, profile, email, offline_access, resource.invoke, chatgpt.tokens.use.direct.
- Validate the ID token signature and claims (issuer, audience, expiry, nonce) before accepting the session.
- Do not enable inference unless the granted scope includes chatgpt.tokens.use.direct.

## Token and request safety
- Keep access, refresh, and ID tokens on-device only; never commit them, log them, or send them to analytics.
- Use Android Keystore-backed encryption. No plaintext fallback.
- Call the documented Responses API with the OAuth bearer token, `store:false`, and wait for `response.completed` before showing a completed answer.
- Provide a clear sign-out/revoke path and handle expired credentials by asking the user to sign in again if refresh fails.

## Compatibility boundaries
- This preview path does not grant access to ChatGPT conversation history.
- Audio/video input, transcription API, Files upload API, image generation, Code Interpreter, native computer use, hosted connectors/MCP, and other listed preview exclusions must not be represented as available.
- App-local tools remain separate and must require explicit manager approval.

## Implementation status
This file records the verified implementation contract only. It does not claim OAuth or GPT messaging is implemented. The current chat placeholder must not be described as a live ChatGPT connection until authorization, token validation, a real Responses request, and a successful Android build are tested.
