package com.ofoq.app

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.ScrollView
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var auth: ChatGPTAuthManager
    private val responses = ChatGPTResponsesClient()
    private val worker = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        auth = ChatGPTAuthManager(this)
        val chatTextView = findViewById<TextView>(R.id.chatTextView)
        val messageInput = findViewById<EditText>(R.id.messageInput)
        val sendButton = findViewById<Button>(R.id.sendButton)
        val scrollView = findViewById<ScrollView>(R.id.chatScrollView)
        val connectButton = findViewById<Button>(R.id.connectButton)
        val connectionStatus = findViewById<TextView>(R.id.connectionStatus)

        fun refreshConnection() {
            val session = auth.currentSession()
            connectionStatus.text = if (session != null)
                "ChatGPT: مرتبط — ${session.email.ifBlank { "الحساب" }} (استخدام الخطة مفعّل)"
            else "ChatGPT: غير مرتبط"
            connectButton.text = if (session != null) "إعادة ربط ChatGPT" else "ربط حساب ChatGPT"
        }
        refreshConnection()

        connectButton.setOnClickListener {
            connectButton.isEnabled = false
            connectionStatus.text = "جارٍ فتح تسجيل الدخول الآمن..."
            auth.signIn { result ->
                runOnUiThread {
                    connectButton.isEnabled = true
                    result.onSuccess {
                        refreshConnection()
                        chatTextView.append("\n\nتم ربط ChatGPT والتحقق من صلاحية استخدام الخطة.")
                    }.onFailure { error ->
                        refreshConnection()
                        connectionStatus.text = "تعذر الربط: ${error.message ?: "خطأ غير معروف"}"
                    }
                }
            }
        }

        sendButton.setOnClickListener {
            val userText = messageInput.text.toString().trim()
            if (userText.isEmpty()) return@setOnClickListener
            val session = auth.currentSession()
            if (session == null) {
                connectionStatus.text = "اربط حساب ChatGPT أولاً."
                return@setOnClickListener
            }
            chatTextView.append("\n\nأنت: $userText\n\nالمستشار: جارٍ الاتصال...")
            messageInput.text.clear()
            sendButton.isEnabled = false
            worker.execute {
                val result = runCatching {
                    val models = responses.listModels(session.accessToken)
                    val model = models.firstOrNull() ?: error("لا توجد نماذج متاحة لهذا الحساب")
                    responses.send(session.accessToken, model.slug, userText)
                }
                runOnUiThread {
                    sendButton.isEnabled = true
                    val answer = result.getOrElse { "تعذر إكمال الرد: ${it.message ?: "خطأ اتصال"}" }
                    chatTextView.append(answer)
                    scrollView.post { scrollView.fullScroll(ScrollView.FOCUS_DOWN) }
                }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
