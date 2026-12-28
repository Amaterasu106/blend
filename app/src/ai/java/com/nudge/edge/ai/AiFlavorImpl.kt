package com.nudge.edge.ai

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nudge.edge.data.EdgeConfig
import com.nudge.edge.data.NotchThemeMode
import com.nudge.edge.ui.theme.LocalNudgeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class AiProviderType(
    val label: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val requiresKey: Boolean
) {
    GEMINI(
        label = "Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        defaultModel = "gemini-2.0-flash",
        requiresKey = true
    ),
    OPENAI_COMPAT(
        label = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        requiresKey = true
    ),
    GROQ(
        label = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        requiresKey = true
    ),
    OPENROUTER(
        label = "Router",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "google/gemini-2.0-flash-001",
        requiresKey = true
    ),
    OLLAMA(
        label = "Ollama",
        defaultBaseUrl = "http://192.168.1.10:11434",
        defaultModel = "llama3.2",
        requiresKey = false
    )
}

data class AiSettings(
    val provider: AiProviderType = AiProviderType.GEMINI,
    val baseUrl: String = AiProviderType.GEMINI.defaultBaseUrl,
    val model: String = AiProviderType.GEMINI.defaultModel,
    val apiKey: String = ""
)

private data class ChatEntry(
    val isUser: Boolean,
    val text: String,
    val badge: String? = null,
    val isError: Boolean = false
)

/**
 * Android Keystore AES-256-GCM encrypted store for BYO API key & AI endpoint preferences.
 * Keys are never hardcoded and never stored in plaintext.
 */
object AiKeyStore {
    private const val PREFS_NAME = "nudge_edge_ai_secure"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "nudge_edge_ai_master_key_v1"
    private const val CIPHER_TRANSFORM = "AES/GCM/NoPadding"

    private const val K_PROVIDER = "provider"
    private const val K_BASE_URL = "base_url"
    private const val K_MODEL = "model"
    private const val K_API_KEY_ENC = "api_key_enc"
    private const val K_API_KEY_IV = "api_key_iv"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plain: String): Pair<String, String> {
        val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val ct = cipher.doFinal(plain.toByteArray(StandardCharsets.UTF_8))
        return Base64.encodeToString(ct, Base64.NO_WRAP) to
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
    }

    private fun decrypt(ctB64: String, ivB64: String): String {
        val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val ct = Base64.decode(ctB64, Base64.NO_WRAP)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), StandardCharsets.UTF_8)
    }

    fun load(context: Context): AiSettings {
        val p = prefs(context)
        val providerName = p.getString(K_PROVIDER, AiProviderType.GEMINI.name).orEmpty()
        val provider = runCatching { AiProviderType.valueOf(providerName) }
            .getOrDefault(AiProviderType.GEMINI)
        val baseUrl = p.getString(K_BASE_URL, provider.defaultBaseUrl)
            ?.takeIf { it.isNotBlank() } ?: provider.defaultBaseUrl
        val model = p.getString(K_MODEL, provider.defaultModel)
            ?.takeIf { it.isNotBlank() } ?: provider.defaultModel
        val enc = p.getString(K_API_KEY_ENC, null)
        val iv = p.getString(K_API_KEY_IV, null)
        val apiKey = if (!enc.isNullOrBlank() && !iv.isNullOrBlank()) {
            runCatching { decrypt(enc, iv) }.getOrDefault("")
        } else ""
        return AiSettings(provider = provider, baseUrl = baseUrl, model = model, apiKey = apiKey)
    }

    fun save(context: Context, settings: AiSettings) {
        val editor = prefs(context).edit()
            .putString(K_PROVIDER, settings.provider.name)
            .putString(K_BASE_URL, settings.baseUrl.trim().ifBlank { settings.provider.defaultBaseUrl })
            .putString(K_MODEL, settings.model.trim().ifBlank { settings.provider.defaultModel })
        if (settings.apiKey.isBlank()) {
            editor.remove(K_API_KEY_ENC).remove(K_API_KEY_IV)
        } else {
            val pair = runCatching { encrypt(settings.apiKey.trim()) }.getOrNull()
            if (pair != null) {
                editor.putString(K_API_KEY_ENC, pair.first)
                editor.putString(K_API_KEY_IV, pair.second)
            }
        }
        editor.apply()
    }

    fun clearKey(context: Context) {
        prefs(context).edit().remove(K_API_KEY_ENC).remove(K_API_KEY_IV).apply()
    }
}

/**
 * BLEND v1.4 AI implementation:
 * - Pure B&W Gemini-replica mobile chat UI + slide-up API key drawer
 * - Multimodal "Ask About This Screen" (RAM-only crop + JPEG base64 -> Gemini inlineData / OpenAI image_url / Ollama images)
 * - Pure HttpURLConnection (zero extra dependencies)
 */
object AiFlavorImpl : AiFlavorProvider {

    override val isAvailable: Boolean = true

    private const val SYSTEM_PROMPT = """You are BLEND AI, a concise Android edge assistant.
Respond ONLY with a single raw JSON object (no markdown fences) matching ONE of these schemas:
- Set ringer: {"action":"ringer","mode":"NORMAL|VIBRATE|SILENT","message":"short status"}
- Set volume (0-100): {"action":"volume","percent":50,"message":"short status"}
- Set brightness (0-100): {"action":"brightness","percent":40,"message":"short status"}
- Flashlight: {"action":"flashlight","enabled":true,"message":"short status"}
- Take screenshot: {"action":"screenshot","message":"short status"}
- Toggle auto-rotation: {"action":"rotation","message":"short status"}
- Launch installed app: {"action":"launch","query":"Maps","message":"short status"}
- General answer / summarize / translate / explain / screen analysis: {"action":"reply","text":"concise helpful answer"}
If the user asks to perform a device action, return the matching action schema; otherwise return {"action":"reply","text":"..."}."""

    override suspend fun ask(
        context: Context,
        prompt: String,
        modeHint: String,
        imageBase64Jpeg: String?
    ): AiCommandResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() && imageBase64Jpeg.isNullOrBlank()) {
            return@withContext AiCommandResult.Error("Enter a prompt or command first.")
        }
        val settings = AiKeyStore.load(context)
        if (settings.provider.requiresKey && settings.apiKey.isBlank()) {
            return@withContext AiCommandResult.Error("Tap the Key icon (top-left) to add your ${settings.provider.label} API key.")
        }

        val userPrompt = when (modeHint) {
            "summarize" -> "Summarize this concisely in 2-4 bullet points:\n\n$cleanPrompt"
            "translate" -> "Translate this into clear natural English (or Hindi if already English):\n\n$cleanPrompt"
            "explain" -> "Explain this simply and briefly:\n\n$cleanPrompt"
            "command" -> "Execute this Android device command:\n$cleanPrompt"
            else -> cleanPrompt.ifEmpty { "Summarize what is shown in this screen capture." }
        }

        val rawResult = runCatching {
            when (settings.provider) {
                AiProviderType.GEMINI -> callGemini(settings, userPrompt, imageBase64Jpeg)
                AiProviderType.OPENAI_COMPAT,
                AiProviderType.GROQ,
                AiProviderType.OPENROUTER -> callOpenAiCompat(settings, userPrompt, imageBase64Jpeg)
                AiProviderType.OLLAMA -> callOllama(settings, userPrompt, imageBase64Jpeg)
            }
        }

        rawResult.fold(
            onSuccess = { parseAiResponse(it) },
            onFailure = { err -> AiCommandResult.Error(err.message ?: "Request failed") }
        )
    }

    private fun callGemini(settings: AiSettings, userPrompt: String, imageB64: String?): String {
        val base = settings.baseUrl.trimEnd('/')
        val url = "$base/v1beta/models/${settings.model}:generateContent?key=${settings.apiKey}"
        val parts = JSONArray().put(JSONObject().put("text", userPrompt))
        if (!imageB64.isNullOrBlank()) {
            parts.put(
                JSONObject().put(
                    "inlineData",
                    JSONObject().put("mimeType", "image/jpeg").put("data", imageB64)
                )
            )
        }
        val body = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", SYSTEM_PROMPT)))
            })
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", parts)
            }))
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.2)
                put("maxOutputTokens", 640)
                put("responseMimeType", "application/json")
            })
        }
        val response = postJson(url, body.toString(), emptyMap())
        val root = JSONObject(response)
        val candidates = root.optJSONArray("candidates")
            ?: throw IllegalStateException("No response from Gemini")
        return candidates.getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .optString("text", "")
    }

    private fun callOpenAiCompat(settings: AiSettings, userPrompt: String, imageB64: String?): String {
        val base = settings.baseUrl.trimEnd('/')
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val userMessage = JSONObject().put("role", "user")
        if (!imageB64.isNullOrBlank()) {
            userMessage.put(
                "content",
                JSONArray()
                    .put(JSONObject().put("type", "text").put("text", userPrompt))
                    .put(
                        JSONObject()
                            .put("type", "image_url")
                            .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$imageB64"))
                    )
            )
        } else {
            userMessage.put("content", userPrompt)
        }
        val body = JSONObject().apply {
            put("model", settings.model)
            put("temperature", 0.2)
            put("max_tokens", 640)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                put(userMessage)
            })
        }
        val headers = mapOf("Authorization" to "Bearer ${settings.apiKey}")
        val response = postJson(url, body.toString(), headers)
        return JSONObject(response)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .optString("content", "")
    }

    private fun callOllama(settings: AiSettings, userPrompt: String, imageB64: String?): String {
        val base = settings.baseUrl.trimEnd('/')
        val url = if (base.endsWith("/api/chat")) base else "$base/api/chat"
        val userMessage = JSONObject().put("role", "user").put("content", userPrompt)
        if (!imageB64.isNullOrBlank()) {
            userMessage.put("images", JSONArray().put(imageB64))
        }
        val body = JSONObject().apply {
            put("model", settings.model)
            put("stream", false)
            put("format", "json")
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                put(userMessage)
            })
        }
        val response = postJson(url, body.toString(), emptyMap())
        return JSONObject(response).getJSONObject("message").optString("content", "")
    }

    private fun postJson(urlStr: String, jsonBody: String, headers: Map<String, String>): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.use { os ->
                os.write(jsonBody.toByteArray(StandardCharsets.UTF_8))
                os.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = if (stream != null) {
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            } else ""
            if (code !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(text).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "HTTP $code"
                throw IllegalStateException(errMsg)
            }
            text
        } finally {
            conn.disconnect()
        }
    }

    private fun parseAiResponse(raw: String): AiCommandResult {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val obj = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: return AiCommandResult.Reply(trimmed.ifBlank { "Done." })

        return when (obj.optString("action").lowercase()) {
            "ringer" -> {
                val mode = obj.optString("mode", "NORMAL").uppercase()
                AiCommandResult.SetRinger(mode, obj.optString("message", "Ringer → $mode"))
            }
            "volume" -> {
                val pct = obj.optInt("percent", 50).coerceIn(0, 100)
                AiCommandResult.SetVolume(pct, obj.optString("message", "Volume → $pct%"))
            }
            "brightness" -> {
                val pct = obj.optInt("percent", 50).coerceIn(0, 100)
                AiCommandResult.SetBrightness(pct, obj.optString("message", "Brightness → $pct%"))
            }
            "flashlight", "torch" -> {
                val en = obj.optBoolean("enabled", true)
                AiCommandResult.SetTorch(en, obj.optString("message", if (en) "Flashlight ON" else "Flashlight OFF"))
            }
            "screenshot" -> AiCommandResult.TakeScreenshot(obj.optString("message", "Taking screenshot"))
            "rotation", "rotate" -> AiCommandResult.ToggleRotation(obj.optString("message", "Toggling rotation"))
            "launch", "open" -> {
                val q = obj.optString("query", "").trim()
                if (q.isEmpty()) AiCommandResult.Reply("Which app should I open?")
                else AiCommandResult.LaunchApp(q, obj.optString("message", "Opening $q"))
            }
            "reply" -> AiCommandResult.Reply(obj.optString("text", "Done."))
            else -> AiCommandResult.Reply(obj.optString("text", trimmed))
        }
    }

    @Composable
    override fun SettingsCard(config: EdgeConfig, onTick: () -> Unit) {
        val c = LocalNudgeColors.current
        val context = androidx.compose.ui.platform.LocalContext.current
        val scope = rememberCoroutineScope()

        var settings by remember { mutableStateOf(AiKeyStore.load(context)) }
        var showKey by remember { mutableStateOf(false) }
        var testing by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf<String?>(null) }
        var statusOk by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(c.card)
                .border(1.dp, c.border, RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = c.accent, modifier = Modifier.size(16.dp))
                    Text("API Key & Provider", color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Text("Keystore AES", color = c.muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(c.pill)
                    .horizontalScroll(rememberScrollState())
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                AiProviderType.entries.forEach { prov ->
                    val active = settings.provider == prov
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) c.accent else Color.Transparent)
                            .clickable {
                                onTick()
                                settings = settings.copy(
                                    provider = prov,
                                    baseUrl = prov.defaultBaseUrl,
                                    model = prov.defaultModel
                                )
                                AiKeyStore.save(context, settings)
                                status = null
                            }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = prov.label,
                            color = if (active) c.accentFg else c.muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            if (settings.provider.requiresKey) {
                AiInputField(
                    label = "API Key (encrypted locally)",
                    value = settings.apiKey,
                    placeholder = if (settings.provider == AiProviderType.GEMINI) "AIza..." else "sk-...",
                    masked = !showKey,
                    onValueChange = { settings = settings.copy(apiKey = it) },
                    trailing = {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = "Toggle visibility",
                            tint = if (showKey) c.accent else c.muted,
                            modifier = Modifier.size(16.dp).clickable { showKey = !showKey }
                        )
                    }
                )
            }

            AiInputField(
                label = "Endpoint Base URL",
                value = settings.baseUrl,
                placeholder = settings.provider.defaultBaseUrl,
                masked = false,
                onValueChange = { settings = settings.copy(baseUrl = it) }
            )

            AiInputField(
                label = "Model",
                value = settings.model,
                placeholder = settings.provider.defaultModel,
                masked = false,
                onValueChange = { settings = settings.copy(model = it) }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(c.accent)
                        .clickable {
                            onTick()
                            AiKeyStore.save(context, settings)
                            statusOk = true
                            status = "Saved securely on device."
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Save", color = c.accentFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(c.pill)
                        .clickable(enabled = !testing) {
                            onTick()
                            AiKeyStore.save(context, settings)
                            testing = true
                            status = null
                            scope.launch {
                                val res = ask(context, "Reply with the word Ready.", "chat")
                                testing = false
                                when (res) {
                                    is AiCommandResult.Error -> { statusOk = false; status = res.message }
                                    is AiCommandResult.Reply -> { statusOk = true; status = "Connected: ${res.text.take(40)}" }
                                    else -> { statusOk = true; status = "Connected successfully." }
                                }
                            }
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (testing) {
                        CircularProgressIndicator(color = c.text, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    } else {
                        Text("Test API", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (settings.apiKey.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.pill)
                            .clickable {
                                onTick()
                                AiKeyStore.clearKey(context)
                                settings = settings.copy(apiKey = "")
                                statusOk = true
                                status = "API key cleared."
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Clear", color = c.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (!status.isNullOrBlank()) {
                Text(
                    text = status.orEmpty(),
                    color = if (statusOk) c.text else c.muted,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = if (statusOk) FontWeight.SemiBold else FontWeight.Normal
                )
            }

            Text(
                text = "Keys are encrypted with Android Keystore and sent directly to your chosen provider. Use text selection \"BLEND AI\" or \"Ask about this screen\" inside the Circle Dial.",
                color = c.muted,
                fontSize = 10.5.sp,
                lineHeight = 14.sp
            )
        }
    }

    @Composable
    private fun AiInputField(
        label: String,
        value: String,
        placeholder: String,
        masked: Boolean,
        onValueChange: (String) -> Unit,
        trailing: (@Composable () -> Unit)? = null
    ) {
        val c = LocalNudgeColors.current
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.pill)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(placeholder, color = c.muted.copy(alpha = 0.65f), fontSize = 12.sp)
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
                        textStyle = TextStyle(color = c.text, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
        }
    }

    /**
     * Gemini-Replica Pure B&W Mobile Chat UI with model/provider dropdown, slide-up Key drawer,
     * Ask About This Screen chip, floating rounded bottom composer pill, and action badges.
     */
    @Composable
    override fun FloatingBubbleOverlay(
        context: Context,
        config: EdgeConfig,
        prefilledText: String?,
        attachedImageBase64: String?,
        attachedImageLabel: String?,
        onClearAttachment: () -> Unit,
        onRequestScreenAsk: () -> Unit,
        onDismiss: () -> Unit,
        onExecuteAction: (AiCommandResult) -> Unit,
        onHapticTick: () -> Unit,
        onHapticConfirm: () -> Unit
    ) {
        val systemDark = isSystemInDarkTheme()
        val isLight = when (config.notchTheme) {
            NotchThemeMode.OLED -> false
            NotchThemeMode.LIGHT -> true
            NotchThemeMode.AUTO -> !systemDark
        }
        val bg = if (isLight) Color(0xFFFFFFFF) else Color(0xFF000000)
        val surface = if (isLight) Color(0xFFF3F3F6) else Color(0xFF141418)
        val well = if (isLight) Color(0xFFE7E7EC) else Color(0xFF1F1F24)
        val lineHi = if (isLight) Color(0x28000000) else Color(0x32FFFFFF)
        val ink = if (isLight) Color(0xFF000000) else Color(0xFFFFFFFF)
        val inv = if (isLight) Color(0xFFFFFFFF) else Color(0xFF000000)
        val muted = if (isLight) Color(0xFF5A5A60) else Color(0xFF8E8E94)

        val scope = rememberCoroutineScope()
        val clipboard = LocalClipboardManager.current
        var settings by remember { mutableStateOf(AiKeyStore.load(context)) }
        var showModelMenu by remember { mutableStateOf(false) }
        var showKeyDrawer by remember { mutableStateOf(false) }
        var draft by remember(prefilledText) { mutableStateOf(prefilledText.orEmpty()) }
        var loading by remember { mutableStateOf(false) }
        val messages = remember { mutableStateListOf<ChatEntry>() }
        val scrollState = rememberScrollState()

        fun sendMessage(rawPrompt: String, imgB64: String? = attachedImageBase64, imgBadge: String? = attachedImageLabel) {
            val q = rawPrompt.trim()
            if ((q.isEmpty() && imgB64.isNullOrBlank()) || loading) return
            onHapticTick()
            messages.add(ChatEntry(isUser = true, text = q.ifEmpty { "Analyze this screen" }, badge = imgBadge))
            draft = ""
            onClearAttachment()
            loading = true
            scope.launch {
                val res = ask(context, q, "chat", imgB64)
                loading = false
                when (res) {
                    is AiCommandResult.Reply -> {
                        onHapticConfirm()
                        messages.add(ChatEntry(isUser = false, text = res.text, badge = imgBadge))
                    }
                    is AiCommandResult.Error -> {
                        messages.add(ChatEntry(isUser = false, text = res.message, isError = true))
                    }
                    else -> {
                        onHapticConfirm()
                        onExecuteAction(res)
                        val msg = when (res) {
                            is AiCommandResult.SetRinger -> res.message
                            is AiCommandResult.SetVolume -> res.message
                            is AiCommandResult.SetBrightness -> res.message
                            is AiCommandResult.SetTorch -> res.message
                            is AiCommandResult.TakeScreenshot -> res.message
                            is AiCommandResult.ToggleRotation -> res.message
                            is AiCommandResult.LaunchApp -> res.message
                            else -> "Done."
                        }
                        messages.add(ChatEntry(isUser = false, text = msg, badge = "ACTION · ${msg.uppercase().take(18)}"))
                    }
                }
            }
        }

        // Auto-submit prefilled screen-ask prompt once attached!
        LaunchedEffect(prefilledText, attachedImageBase64) {
            if (!attachedImageBase64.isNullOrBlank() && !prefilledText.isNullOrBlank()) {
                sendMessage(prefilledText, attachedImageBase64, attachedImageLabel)
            }
        }

        LaunchedEffect(messages.size, loading) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Gemini Bar: Key Drawer (left), BLEND · model ▾ dropdown (center), New/Close (right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(surface)
                            .border(1.dp, lineHi, CircleShape)
                            .clickable { onHapticTick(); showKeyDrawer = true; showModelMenu = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Key, "API Key", tint = ink, modifier = Modifier.size(18.dp))
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(surface)
                            .border(1.dp, lineHi, CircleShape)
                            .clickable { onHapticTick(); showModelMenu = !showModelMenu; showKeyDrawer = false }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("BLEND", color = ink, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text("· ${settings.model.take(18)}", color = muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = ink, modifier = Modifier.size(16.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (messages.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(surface)
                                    .border(1.dp, lineHi, CircleShape)
                                    .clickable { onHapticTick(); messages.clear() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Refresh, "New chat", tint = ink, modifier = Modifier.size(18.dp))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(surface)
                                .border(1.dp, lineHi, CircleShape)
                                .clickable { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, "Close", tint = ink, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Inline provider dropdown menu
                AnimatedVisibility(visible = showModelMenu) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AiProviderType.entries.forEach { prov ->
                            val active = settings.provider == prov
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) ink else surface)
                                    .border(1.dp, lineHi, CircleShape)
                                    .clickable {
                                        onHapticTick()
                                        settings = settings.copy(
                                            provider = prov,
                                            baseUrl = prov.defaultBaseUrl,
                                            model = prov.defaultModel
                                        )
                                        AiKeyStore.save(context, settings)
                                        showModelMenu = false
                                    }
                                    .padding(horizontal = 13.dp, vertical = 7.dp)
                            ) {
                                Text(prov.label, color = if (active) inv else ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Body: Empty Greeting OR Chat Thread
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = if (messages.isEmpty()) Arrangement.Center else Arrangement.spacedBy(14.dp)
                ) {
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = ink, modifier = Modifier.size(34.dp))
                            Text(
                                text = "Hello",
                                color = ink,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-1).sp
                            )
                            Text(
                                text = if (settings.provider.requiresKey && settings.apiKey.isBlank())
                                    "Tap the Key icon above to add your ${settings.provider.label} key"
                                else
                                    "${settings.provider.label} ready · Ask anything or control your phone",
                                color = muted,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            val chips = listOf(
                                "Mute & dim to 20%" to "Mute and dim brightness to 20%",
                                "Torch on" to "Turn on flashlight",
                                "Open Maps" to "Open Google Maps",
                                "Summarize clipboard" to "Summarize: "
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                chips.chunked(2).forEach { pair ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        pair.forEach { (title, promptText) ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(18.dp))
                                                    .background(surface)
                                                    .border(1.dp, lineHi, RoundedCornerShape(18.dp))
                                                    .clickable {
                                                        if (promptText.endsWith(": ")) {
                                                            val clip = clipboard.getText()?.text.orEmpty()
                                                            draft = promptText + clip.take(600)
                                                        } else {
                                                            sendMessage(promptText)
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                            ) {
                                                Text(title, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        messages.forEach { entry ->
                            if (entry.isUser) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (!entry.badge.isNullOrBlank()) {
                                            Text(
                                                text = entry.badge,
                                                color = muted,
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp))
                                                .background(surface)
                                                .border(1.dp, lineHi, RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp))
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Text(entry.text, color = ink, fontSize = 13.sp, lineHeight = 18.sp)
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(ink),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, null, tint = inv, modifier = Modifier.size(14.dp))
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (!entry.badge.isNullOrBlank()) {
                                            Text(
                                                text = entry.badge,
                                                color = ink,
                                                fontSize = 9.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(surface)
                                                    .border(1.dp, lineHi, CircleShape)
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = entry.text,
                                            color = if (entry.isError) muted else ink,
                                            fontSize = 13.5.sp,
                                            lineHeight = 19.sp
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy",
                                            tint = muted,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable {
                                                    clipboard.setText(AnnotatedString(entry.text))
                                                    onHapticTick()
                                                }
                                        )
                                    }
                                }
                            }
                        }

                        if (loading) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(color = ink, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Text("Thinking…", color = muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }

                // Bottom Gemini Composer Area: "Ask about this screen" chip + floating pill input
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(surface)
                                .border(1.dp, lineHi, CircleShape)
                                .clickable { onHapticTick(); onRequestScreenAsk() }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = ink, modifier = Modifier.size(13.dp))
                            Text("Ask about this screen", color = ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (!attachedImageLabel.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(ink)
                                    .clickable { onClearAttachment() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(attachedImageLabel, color = inv, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                Icon(Icons.Rounded.Close, "Remove", tint = inv, modifier = Modifier.size(12.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(surface)
                            .border(1.dp, lineHi, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(well)
                                .clickable {
                                    val clip = clipboard.getText()?.text.orEmpty()
                                    if (clip.isNotBlank()) draft = (draft + " " + clip).trim()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, "Paste", tint = ink, modifier = Modifier.size(18.dp))
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            if (draft.isEmpty()) {
                                Text("Ask BLEND…", color = muted, fontSize = 13.5.sp)
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                maxLines = 3,
                                textStyle = TextStyle(color = ink, fontSize = 13.5.sp),
                                cursorBrush = SolidColor(ink),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(ink)
                                .clickable(enabled = !loading) { sendMessage(draft) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, "Send", tint = inv, modifier = Modifier.size(18.dp))
                        }
                    }

                    Text(
                        text = "BYO Key · Encrypted via Android Keystore",
                        color = muted.copy(alpha = 0.72f),
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Slide-up API Key Drawer
            AnimatedVisibility(
                visible = showKeyDrawer,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            showKeyDrawer = false
                        },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .background(surface)
                            .border(1.dp, lineHi, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("API Key & Model", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Icon(
                                Icons.Rounded.Close,
                                "Close",
                                tint = ink,
                                modifier = Modifier.size(20.dp).clickable {
                                    settings = AiKeyStore.load(context)
                                    showKeyDrawer = false
                                }
                            )
                        }
                        var keyInput by remember(settings.apiKey) { mutableStateOf(settings.apiKey) }
                        var modelInput by remember(settings.model) { mutableStateOf(settings.model) }
                        var urlInput by remember(settings.baseUrl) { mutableStateOf(settings.baseUrl) }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AiProviderType.entries.forEach { p ->
                                val act = settings.provider == p
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (act) ink else well)
                                        .clickable {
                                            settings = settings.copy(provider = p, baseUrl = p.defaultBaseUrl, model = p.defaultModel)
                                            modelInput = p.defaultModel
                                            urlInput = p.defaultBaseUrl
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(p.label, color = if (act) inv else ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (settings.provider.requiresKey) {
                            DrawerField("API Key", keyInput, if (settings.provider == AiProviderType.GEMINI) "AIza..." else "sk-...", true, ink, well, muted) { keyInput = it }
                        }
                        DrawerField("Model", modelInput, settings.provider.defaultModel, false, ink, well, muted) { modelInput = it }
                        DrawerField("Base URL", urlInput, settings.provider.defaultBaseUrl, false, ink, well, muted) { urlInput = it }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(ink)
                                .clickable {
                                    val saved = settings.copy(apiKey = keyInput, model = modelInput, baseUrl = urlInput)
                                    AiKeyStore.save(context, saved)
                                    settings = saved
                                    onHapticConfirm()
                                    showKeyDrawer = false
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Save Encrypted Key", color = inv, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun DrawerField(
        label: String,
        value: String,
        placeholder: String,
        masked: Boolean,
        ink: Color,
        well: Color,
        muted: Color,
        onValueChange: (String) -> Unit
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = muted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(well)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (value.isEmpty()) Text(placeholder, color = muted.copy(alpha = 0.7f), fontSize = 12.sp)
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
                    textStyle = TextStyle(color = ink, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(ink),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    /**
     * Gemini-style "Ask About This Screen" overlay:
     * - 4-corner capture reticle over live RAM-only screenshot
     * - Interactive drag-to-highlight region box cropped strictly in RAM
     * - Quick action chips forwarding into Gemini-replica BLEND AI chat
     */
    @Composable
    override fun ScreenAskOverlay(
        context: Context,
        config: EdgeConfig,
        capturedBitmap: Bitmap?,
        accessibilityConnected: Boolean,
        onOpenAccessibilitySettings: () -> Unit,
        onSubmitScreenQuery: (prompt: String, imageBase64Jpeg: String?, scopeLabel: String) -> Unit,
        onDismiss: () -> Unit,
        onHapticTick: () -> Unit,
        onHapticConfirm: () -> Unit
    ) {
        val density = LocalDensity.current
        var selRect by remember { mutableStateOf<Rect?>(null) }
        var dragStart by remember { mutableStateOf(Offset.Zero) }
        var prompt by remember { mutableStateOf("") }
        var canvasSize by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }

        fun submitQuery(raw: String) {
            val q = raw.trim().ifEmpty { "Summarize what is on my screen" }
            val r = selRect
            val scopeLabel = if (capturedBitmap == null) {
                "NO CAPTURE"
            } else if (r != null && r.width > 36f && r.height > 36f) {
                "SCREEN REGION"
            } else {
                "FULL SCREEN"
            }
            onHapticConfirm()
            val encoded = capturedBitmap?.let { bmp ->
                val targetBmp = if (r != null && r.width > 36f && r.height > 36f && canvasSize.width > 0f && canvasSize.height > 0f) {
                    val sx = bmp.width / canvasSize.width
                    val sy = bmp.height / canvasSize.height
                    val left = (r.left * sx).roundToInt().coerceIn(0, bmp.width - 1)
                    val top = (r.top * sy).roundToInt().coerceIn(0, bmp.height - 1)
                    val right = (r.right * sx).roundToInt().coerceIn(left + 1, bmp.width)
                    val bottom = (r.bottom * sy).roundToInt().coerceIn(top + 1, bmp.height)
                    runCatching { Bitmap.createBitmap(bmp, left, top, right - left, bottom - top) }.getOrDefault(bmp)
                } else bmp
                ByteArrayOutputStream().use { baos ->
                    targetBmp.compress(Bitmap.CompressFormat.JPEG, 78, baos)
                    if (targetBmp !== bmp) targetBmp.recycle()
                    Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                }
            }
            onSubmitScreenQuery(q, encoded, scopeLabel)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Capture canvas with 4-corner reticle + drag-to-highlight box
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(capturedBitmap) {
                        detectDragGestures(
                            onDragStart = { pos ->
                                dragStart = pos
                                selRect = Rect(pos, pos)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val cur = change.position
                                selRect = Rect(
                                    left = min(dragStart.x, cur.x).coerceIn(0f, size.width.toFloat()),
                                    top = min(dragStart.y, cur.y).coerceIn(0f, size.height.toFloat()),
                                    right = max(dragStart.x, cur.x).coerceIn(0f, size.width.toFloat()),
                                    bottom = max(dragStart.y, cur.y).coerceIn(0f, size.height.toFloat())
                                )
                            },
                            onDragEnd = {
                                val r = selRect
                                if (r != null && (r.width < 28f || r.height < 28f)) selRect = null
                                else onHapticTick()
                            }
                        )
                    }
            ) {
                val cw = with(density) { maxWidth.toPx() }
                val ch = with(density) { maxHeight.toPx() }
                canvasSize = androidx.compose.ui.geometry.Size(cw, ch)

                if (capturedBitmap != null) {
                    Image(
                        bitmap = capturedBitmap.asImageBitmap(),
                        contentDescription = "Screen capture",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle scrim outside selection
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f)))
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(32.dp))
                        Text(
                            text = if (accessibilityConnected) "Could not capture screen" else "Enable Accessibility for instant capture",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "On Android 11+, BLEND captures the screen strictly in RAM with zero extra dialog and never writes images to storage.",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        if (!accessibilityConnected) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable { onOpenAccessibilitySettings() }
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
                            ) {
                                Text("Open Accessibility Settings", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 4-Corner Capture Reticle + User Region Box
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val m = 12.dp.toPx()
                    val arm = 26.dp.toPx()
                    val sw = 2.5.dp.toPx()
                    // Top-left
                    drawLine(Color.White, Offset(m, m), Offset(m + arm, m), sw)
                    drawLine(Color.White, Offset(m, m), Offset(m, m + arm), sw)
                    // Top-right
                    drawLine(Color.White, Offset(size.width - m - arm, m), Offset(size.width - m, m), sw)
                    drawLine(Color.White, Offset(size.width - m, m), Offset(size.width - m, m + arm), sw)
                    // Bottom-left
                    drawLine(Color.White, Offset(m, size.height - m), Offset(m + arm, size.height - m), sw)
                    drawLine(Color.White, Offset(m, size.height - m - arm), Offset(m, size.height - m), sw)
                    // Bottom-right
                    drawLine(Color.White, Offset(size.width - m - arm, size.height - m), Offset(size.width - m, size.height - m), sw)
                    drawLine(Color.White, Offset(size.width - m, size.height - m - arm), Offset(size.width - m, size.height - m), sw)

                    val r = selRect
                    if (r != null && r.width > 8f && r.height > 8f) {
                        drawRect(Color.White.copy(alpha = 0.14f), topLeft = Offset(r.left, r.top), size = androidx.compose.ui.geometry.Size(r.width, r.height))
                        drawRect(Color.White, topLeft = Offset(r.left, r.top), size = androidx.compose.ui.geometry.Size(r.width, r.height), style = Stroke(width = 2.dp.toPx()))
                    }
                }

                // Map selection box coordinates visually using bitmap scale on submit
                // Top whisper bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.8f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .clickable { onDismiss() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Close", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Drag to highlight", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.8f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .clickable { selRect = null; onHapticTick() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(if (selRect != null) "Reset" else "Full", color = Color.White, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                    }
                }

                // Note: scale selRect from canvas px to bitmap px safely if user taps submit
                if (capturedBitmap != null && selRect != null && cw > 0f && ch > 0f) {
                    val r = selRect!!
                    val sx = capturedBitmap.width / cw
                    val sy = capturedBitmap.height / ch
                    val mappedPctW = ((abs(r.width) / cw) * 100f).roundToInt()
                    val mappedPctH = ((abs(r.height) / ch) * 100f).roundToInt()
                    if (mappedPctW > 4 && mappedPctH > 4) {
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(r.left.roundToInt().coerceAtLeast(8), (r.top - 26f).roundToInt().coerceAtLeast(52)) }
                                .clip(CircleShape)
                                .background(Color.White)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "${(r.width * sx).roundToInt()}×${(r.height * sy).roundToInt()}px",
                                color = Color.Black,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // Bottom Floating Sheet
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(Color(0xFF0E0E11))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(13.dp))
                        Text(
                            text = if (selRect != null) "Region selected" else "Full screen attached",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text("RAM-only", color = Color.White.copy(alpha = 0.48f), fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Summarize screen", "Explain this", "Translate", "Extract text").forEach { chip ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                .clickable { submitQuery(chip) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(chip, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color(0xFF19191F))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (prompt.isEmpty()) Text("Ask about this screen…", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
                        BasicTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable { submitQuery(prompt) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.ArrowUpward, "Ask", tint = Color.Black, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}
