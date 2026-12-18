package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.model.AppConstants
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "LiveChatViewModel"
private const val PRIMARY_TIMEOUT_MS = 12_000L
private const val FALLBACK_TIMEOUT_MS = 20_000L
private const val ADMIN_ESCALATION_MARKER = "[HUBUNGI_ADMIN]"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val suggestAdmin: Boolean = false,
    val relatedQuestion: String = "",
)

data class LiveChatUiState(
    val messages: List<ChatMessage> = listOf(
        ChatMessage(
            id = "greeting",
            isUser = false,
            text = "Halo! Saya **Tera**, asisten virtual LANTERA MEKARSARI. Tanyakan seputar ${AppConstants.SERVICES.size} layanan surat, syarat berkas, jam pelayanan, atau cara pakai aplikasi.\n\nButuh bantuan khusus atau cek berkas? Ketuk **Admin WA** kapan saja.",
            suggestAdmin = false,
        )
    ),
    val isLoading: Boolean = false,
    val streamingText: String = "",
    val errorMessage: String? = null,
    val lastUserQuestion: String = "",
)

class LiveChatViewModel : ViewModel() {

    private val systemPrompt: Content by lazy {
        val servicesSummary = AppConstants.SERVICES.joinToString("\n") { svc ->
            val req = svc.requiredAttachments.joinToString(", ") {
                AppConstants.attachmentDisplay(svc.code, it).first
            }
            val opt = svc.optionalAttachments.joinToString(", ") {
                AppConstants.attachmentDisplay(svc.code, it).first
            }
            "- ${svc.code} ${svc.title} | Wajib: $req | Opsional: $opt"
        }
        val wilayahSummary = AppConstants.RW_BY_LINGKUNGAN.entries.joinToString("\n") { (ling, rws) ->
            "- $ling: RW ${rws.joinToString(", ")} (RT 001–015)"
        }
        val contactsSummary = AppConstants.EMERGENCY_CONTACTS.joinToString("\n") { c ->
            "- ${c.name} (${c.role}): ${c.displayPhone}"
        }
        content {
            text(
                """
                Kamu adalah **Tera**, asisten virtual resmi LANTERA MEKARSARI (Kelurahan Mekarsari, Kec. Banjar, Kota Banjar).

                ATURAN:
                1. Jawab bahasa Indonesia yang ramah, ringkas, langsung ke inti (maks. 3–4 kalimat atau poin singkat bila menjelaskan syarat).
                2. Gunakan HANYA fakta di bawah. Jangan mengarang biaya, aturan, sanksi, atau jadwal selesai.
                3. Jangan pernah menjanjikan "1 hari kerja" atau "1–2 hari kerja". Jika ditanya lama proses: menyesuaikan kelengkapan berkas, antrean, dan verifikasi Ketua RT, Ketua RW, serta Admin; pantau di menu **Lacak Berkas**.
                4. Kamu tidak punya akses ke data pribadi atau status berkas warga.
                5. Akhiri dengan penanda persis [HUBUNGI_ADMIN] di baris terakhir (tanpa teks setelahnya) HANYA jika: di luar data di bawah; cek status/nomor surat/revisi/penolakan/percepatan; aduan/komplain; biaya/tarif; pengecualian syarat atau koreksi data terkirim; warga meminta admin/WhatsApp.
                6. Jika pertanyaan terjawab tuntas dari data di bawah, JANGAN tulis [HUBUNGI_ADMIN]. Jangan tulis tautan WA mentah (tombol WA muncul otomatis).

                INFO KANTOR:
                - ${AppConstants.DEFAULT_OFFICE_NAME}, ${AppConstants.DEFAULT_OFFICE_ADDRESS}
                - Telp: ${AppConstants.DEFAULT_OFFICE_PHONE} | Email: ${AppConstants.DEFAULT_OFFICE_EMAIL} | Web: ${AppConstants.DEFAULT_OFFICE_WEBSITE}
                - Jam: Sen–Kam 07.30–15.30 WIB, Jum'at 07.30–16.00 WIB. Sab/Min/libur nasional tutup.
                - Alur: Masuk Akun Google → **Ajukan Layanan** → pilih surat → isi data & Lingkungan/RT/RW → unggah foto berkas (kamera/galeri) & cek preview → kirim → pantau di **Lacak Berkas** (Verifikasi RT, Verifikasi RW, Verifikasi Admin, Diproses, Disetujui, Selesai, Ditolak).
                - Domisili: Domisili Tempat Tinggal (F.11), Domisili Lembaga/Yayasan/Perseroan Terbatas (PT)/Persekutuan Commanditer (CV)/Sekolah (F.13), Domisili Tempat Usaha (F.28).

                ${AppConstants.SERVICES.size} LAYANAN SURAT:
                $servicesSummary

                WILAYAH:
                $wilayahSummary

                KONTAK PENTING:
                $contactsSummary
                """.trimIndent()
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel, maxTokens: Int): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.25f
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt,
        )

    private val primaryModel by lazy {
        // Ultra-fast model with minimal thinking for low-latency interactive Live Chat.
        createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            maxTokens = 1024,
        )
    }

    private val fallbackModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps failover fast.
        createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            maxTokens = 2048,
        )
    }

    private val history = mutableListOf<Content>()

    private val _uiState = MutableStateFlow(LiveChatUiState())
    val uiState: StateFlow<LiveChatUiState> = _uiState.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun stripStreamingMarker(raw: String): String {
        val withoutFull = raw.replace(ADMIN_ESCALATION_MARKER, "")
        // Avoid flickering partial marker characters like "[HUBUNGI_" while streaming.
        val openIdx = withoutFull.lastIndexOf('[')
        if (openIdx != -1) {
            val tail = withoutFull.substring(openIdx)
            if (ADMIN_ESCALATION_MARKER.startsWith(tail)) {
                return withoutFull.substring(0, openIdx).trimEnd()
            }
        }
        return withoutFull.trimEnd()
    }

    fun sendMessage(rawInput: String) {
        val prompt = rawInput.trim()
        if (prompt.isEmpty() || _uiState.value.isLoading) return

        val userMsg = ChatMessage(isUser = true, text = prompt)
        _uiState.update { state ->
            state.copy(
                messages = state.messages + userMsg,
                isLoading = true,
                streamingText = "",
                errorMessage = null,
                lastUserQuestion = prompt,
            )
        }
        requestReply(prompt)
    }

    fun retryLastMessage() {
        val state = _uiState.value
        val prompt = state.lastUserQuestion.trim()
        if (prompt.isEmpty() || state.isLoading) return
        _uiState.update {
            it.copy(
                isLoading = true,
                streamingText = "",
                errorMessage = null,
            )
        }
        requestReply(prompt)
    }

    private fun requestReply(prompt: String) {
        viewModelScope.launch {
            try {
                val replyRaw = runWithFallback { model ->
                    _uiState.update { it.copy(streamingText = "") }
                    val chat = model.startChat(history = history.takeLast(8))
                    val buffer = StringBuilder()
                    chat.sendMessageStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            val visible = stripStreamingMarker(buffer.toString())
                            _uiState.update { it.copy(streamingText = visible) }
                        }
                    }
                    buffer.toString()
                }

                val suggestAdmin = replyRaw.contains(ADMIN_ESCALATION_MARKER)
                val cleanReply = replyRaw.replace(ADMIN_ESCALATION_MARKER, "").trim()

                if (cleanReply.isNotBlank()) {
                    history.add(content("user") { text(prompt) })
                    history.add(content("model") { text(cleanReply) })
                    val assistantMsg = ChatMessage(
                        isUser = false,
                        text = cleanReply,
                        suggestAdmin = suggestAdmin,
                        relatedQuestion = prompt,
                    )
                    _uiState.update { state ->
                        state.copy(
                            messages = state.messages + assistantMsg,
                            isLoading = false,
                            streamingText = "",
                        )
                    }
                    if (BuildConfig.DEBUG) {
                        Log.d(TAG, "Tera replied (${cleanReply.length} chars, escalate=$suggestAdmin)")
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            streamingText = "",
                            errorMessage = "Tera tidak mengembalikan jawaban. Silakan coba lagi atau hubungi Admin via WhatsApp.",
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Live chat timed out after fallback attempt", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        streamingText = "",
                        errorMessage = "Waktu tunggu jawaban Tera habis. Silakan coba lagi atau hubungi Admin via WhatsApp.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live chat failed", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        streamingText = "",
                        errorMessage = e.localizedMessage
                            ?: "Gagal terhubung ke Tera. Silakan coba lagi atau hubungi Admin via WhatsApp.",
                    )
                }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
