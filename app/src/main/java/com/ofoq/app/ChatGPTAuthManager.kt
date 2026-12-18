package com.ofoq.app

import android.app.Activity
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.browser.customtabs.CustomTabsIntent
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import java.util.UUID
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Native Sign in with ChatGPT flow for locally-run open-source apps.
 * Credentials are encrypted with an Android Keystore AES-GCM key and never logged.
 */
class ChatGPTAuthManager(private val activity: Activity) {
    data class Session(val accessToken: String, val email: String, val clientId: String, val scopes: String)
    private val prefs = activity.getSharedPreferences("ofoq_secure_session", Activity.MODE_PRIVATE)
    private val http = OkHttpClient.Builder().build()
    private val worker = Executors.newSingleThreadExecutor()

    fun hasSession(): Boolean = readSession() != null

    fun signIn(done: (Result<Session>) -> Unit) {
        worker.execute {
            try {
                // OpenAI requires UUID host IDs to use the urn:uuid: URI form.
                // Migrate an ID created by earlier builds without changing its UUID.
                val savedHostId = prefs.getString("host_id", null)
                val hostId = when {
                    savedHostId == null -> "urn:uuid:${UUID.randomUUID()}"
                    savedHostId.startsWith("urn:uuid:") -> savedHostId
                    else -> "urn:uuid:$savedHostId"
                }.also {
                    prefs.edit().putString("host_id", it).apply()
                }
                val existing = readSession()
                val clientId = existing?.clientId ?: "dynamic_agent_client"
                val state = randomUrlSafe(32)
                val nonce = randomUrlSafe(32)
                val verifier = randomUrlSafe(48)
                val challenge = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

                ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                    server.soTimeout = 180_000
                    val redirect = "http://127.0.0.1:${server.localPort}/auth/callback"
                    val uri = Uri.parse("https://auth.openai.com/api/accounts/authorize").buildUpon()
                        .appendQueryParameter("client_id", clientId)
                        .apply {
                            if (existing == null) appendQueryParameter("agent_name_hint", "OFOQ")
                        }
                        .appendQueryParameter("ext_agent_host_id", hostId)
                        .appendQueryParameter("response_type", "code")
                        .appendQueryParameter("redirect_uri", redirect)
                        .appendQueryParameter("scope", "openid profile email offline_access resource.invoke chatgpt.tokens.use.direct")
                        .appendQueryParameter("resource", "https://api.openai.com/v1")
                        .appendQueryParameter("state", state)
                        .appendQueryParameter("nonce", nonce)
                        .appendQueryParameter("code_challenge_method", "S256")
                        .appendQueryParameter("code_challenge", challenge)
                        .build()
                    activity.runOnUiThread {
                        CustomTabsIntent.Builder().build().launchUrl(activity, uri)
                    }
                    server.accept().use { socket ->
                        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                        val firstLine = reader.readLine() ?: error("Empty OAuth callback")
                        while (reader.readLine()?.isNotEmpty() == true) { }
                        val target = firstLine.split(" ").getOrNull(1) ?: error("Invalid callback")
                        val callbackUri = Uri.parse("http://127.0.0.1${target}")
                        val returnedState = callbackUri.getQueryParameter("state")
                        require(returnedState == state) { "OAuth state mismatch" }
                        val oauthError = callbackUri.getQueryParameter("error")
                        if (oauthError != null) error("Authorization was not granted: $oauthError")
                        val code = callbackUri.getQueryParameter("code") ?: error("Missing authorization code")
                        val issuedClientId = callbackUri.getQueryParameter("client_id")
                            ?: if (existing != null) existing.clientId else error("Missing issued client ID")
                        if (existing != null) require(issuedClientId == existing.clientId) { "Unexpected client ID" }
                        val response = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nConnection: close\r\n\r\n<html><meta name='viewport' content='width=device-width'><body>تم تسجيل الدخول. يمكنك العودة إلى أُفُق.</body></html>"
                        val out: OutputStream = socket.getOutputStream()
                        out.write(response.toByteArray(Charsets.UTF_8)); out.flush()
                        val tokenBody = FormBody.Builder()
                            .add("grant_type", "authorization_code")
                            .add("client_id", issuedClientId)
                            .add("code", code)
                            .add("code_verifier", verifier)
                            .add("redirect_uri", redirect)
                            .add("resource", "https://api.openai.com/v1")
                            .build()
                        val tokenRequest = Request.Builder()
                            .url("https://auth.openai.com/api/accounts/oauth/token")
                            .post(tokenBody).build()
                        val tokenJson = http.newCall(tokenRequest).execute().use { responseToken ->
                            if (!responseToken.isSuccessful) error("Token exchange failed (HTTP ${responseToken.code})")
                            JSONObject(responseToken.body?.string() ?: error("Empty token response"))
                        }
                        val access = tokenJson.optString("access_token")
                        val idToken = tokenJson.optString("id_token")
                        val grantedScopes = tokenJson.optString("scope")
                        require(access.isNotBlank() && idToken.isNotBlank()) { "Missing OAuth credentials" }
                        require(grantedScopes.split(" ").contains("chatgpt.tokens.use.direct")) {
                            "ChatGPT plan usage permission was not granted"
                        }
                        val identity = verifyIdToken(idToken, issuedClientId, nonce)
                        val session = Session(access, identity.optString("email"), issuedClientId, grantedScopes)
                        saveSession(session, idToken, tokenJson.optString("refresh_token"))
                        done(Result.success(session))
                    }
                }
            } catch (t: Throwable) {
                done(Result.failure(t))
            }
        }
    }

    fun currentSession(): Session? = readSession()

    private fun readSession(): Session? {
        return try {
            val blob = prefs.getString("session_blob", null) ?: return null
            val j = JSONObject(decrypt(blob))
            Session(j.getString("access"), j.optString("email"), j.getString("client"), j.getString("scopes"))
        } catch (_: Throwable) { null }
    }

    private fun saveSession(s: Session, idToken: String, refreshToken: String) {
        val j = JSONObject().put("access", s.accessToken).put("email", s.email)
            .put("client", s.clientId).put("scopes", s.scopes)
            .put("id_token", idToken).put("refresh_token", refreshToken)
        prefs.edit().putString("session_blob", encrypt(j.toString())).apply()
    }

    private fun verifyIdToken(jwt: String, clientId: String, expectedNonce: String): JSONObject {
        val parts = jwt.split(".")
        require(parts.size == 3) { "Malformed ID token" }
        val decoder = Base64.getUrlDecoder()
        val header = JSONObject(String(decoder.decode(parts[0]), Charsets.UTF_8))
        val claims = JSONObject(String(decoder.decode(parts[1]), Charsets.UTF_8))
        require(header.optString("alg") == "RS256") { "Unsupported ID token algorithm" }
        val discovery = http.newCall(Request.Builder().url("https://auth.openai.com/.well-known/openid-configuration").build())
            .execute().use { JSONObject(it.body?.string() ?: error("OIDC discovery failed")) }
        val jwksUri = discovery.getString("jwks_uri")
        val jwks = http.newCall(Request.Builder().url(jwksUri).build()).execute()
            .use { JSONObject(it.body?.string() ?: error("JWKS unavailable")) }
        val keys = jwks.getJSONArray("keys")
        var publicKey: java.security.PublicKey? = null
        for (i in 0 until keys.length()) {
            val key = keys.getJSONObject(i)
            if (key.optString("kid") == header.optString("kid") && key.optString("kty") == "RSA") {
                val n = java.math.BigInteger(1, decoder.decode(key.getString("n")))
                val e = java.math.BigInteger(1, decoder.decode(key.getString("e")))
                publicKey = KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(n, e))
                break
            }
        }
        val verifier = Signature.getInstance("SHA256withRSA")
        verifier.initVerify(publicKey ?: error("Signing key not found"))
        verifier.update("${parts[0]}.${parts[1]}".toByteArray(Charsets.US_ASCII))
        require(verifier.verify(decoder.decode(parts[2]))) { "Invalid ID token signature" }
        require(claims.optString("iss") == "https://auth.openai.com") { "Invalid ID token issuer" }
        val aud = claims.opt("aud")
        val audienceMatches = if (aud is org.json.JSONArray) (0 until aud.length()).any { aud.optString(it) == clientId } else aud == clientId
        require(audienceMatches) { "Invalid ID token audience" }
        require(claims.optLong("exp") > System.currentTimeMillis() / 1000) { "ID token expired" }
        require(claims.optString("nonce") == expectedNonce) { "ID token nonce mismatch" }
        return claims
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("ofoq_chatgpt_aes", null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder("ofoq_chatgpt_aes",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(cipher.iv) + ":" + Base64.getEncoder().encodeToString(encrypted)
    }

    private fun decrypt(value: String): String {
        val pieces = value.split(":")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, Base64.getDecoder().decode(pieces[0])))
        return String(cipher.doFinal(Base64.getDecoder().decode(pieces[1])), Charsets.UTF_8)
    }

    private fun randomUrlSafe(bytes: Int): String {
        val data = ByteArray(bytes); SecureRandom().nextBytes(data)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data)
    }
}
