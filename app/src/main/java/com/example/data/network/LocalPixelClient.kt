package com.example.data.network

import android.util.Base64
import com.example.data.ConnectionState
import com.example.data.GenerationParams
import com.example.data.ProtocolAdapter
import com.example.data.ServerConnectionStatus
import com.example.data.ServerPresetType
import com.example.data.local.ServerProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

data class GeneratedImageBytes(
    val bytes: ByteArray,
    val seed: Long?,
)

data class GenerationResponse(
    val images: List<GeneratedImageBytes>,
    val effectivePrompt: String,
    val modelLabel: String,
    val durationMs: Long,
)

class LocalPixelClient {
    private val baseClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val activeCall = AtomicReference<Call?>(null)

    fun cancelCurrent() {
        activeCall.getAndSet(null)?.cancel()
    }

    suspend fun ping(server: ServerProfileEntity): ServerConnectionStatus = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(server.baseUrl)
            ?: return@withContext ServerConnectionStatus(
                state = ConnectionState.OFFLINE,
                message = "Некорректный URL. Пример: http://192.168.1.100:7860",
                checkedAt = System.currentTimeMillis(),
            )

        val healthPath = server.healthPath.trim().ifEmpty { server.protocolEnum.defaultHealthPath }
        val url = joinUrl(baseUrl, healthPath)
        val client = baseClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()

        val reqBuilder = Request.Builder().url(url).get()
        if (server.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${server.apiKey.trim()}")
        }

        val start = System.currentTimeMillis()
        try {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                val bodyPreview = resp.body?.string()?.take(180).orEmpty()
                if (resp.isSuccessful) {
                    val modelHint = extractModelHint(bodyPreview)
                    ServerConnectionStatus(
                        state = ConnectionState.ONLINE,
                        latencyMs = latency,
                        message = if (modelHint != null) "В сети • $modelHint" else "В сети • HTTP ${resp.code}",
                        checkedAt = System.currentTimeMillis(),
                    )
                } else if (resp.code == 404 || resp.code == 405) {
                    // Fallback check against base URL root
                    fallbackRootPing(client, baseUrl, server.apiKey, start, resp.code)
                } else {
                    ServerConnectionStatus(
                        state = ConnectionState.OFFLINE,
                        latencyMs = latency,
                        message = "Ошибка HTTP ${resp.code}: ${resp.message}",
                        checkedAt = System.currentTimeMillis(),
                    )
                }
            }
        } catch (e: Exception) {
            ServerConnectionStatus(
                state = ConnectionState.OFFLINE,
                message = friendlyNetworkError(e, baseUrl),
                checkedAt = System.currentTimeMillis(),
            )
        }
    }

    private fun fallbackRootPing(
        client: OkHttpClient,
        baseUrl: String,
        apiKey: String,
        start: Long,
        initialCode: Int,
    ): ServerConnectionStatus {
        val reqBuilder = Request.Builder().url(baseUrl).get()
        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
        }
        return try {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                if (resp.isSuccessful || resp.code in 400..405) {
                    ServerConnectionStatus(
                        state = ConnectionState.ONLINE,
                        latencyMs = latency,
                        message = "Сервер отвечает (HTTP ${resp.code}, health=$initialCode)",
                        checkedAt = System.currentTimeMillis(),
                    )
                } else {
                    ServerConnectionStatus(
                        state = ConnectionState.OFFLINE,
                        latencyMs = latency,
                        message = "HTTP ${resp.code} на $baseUrl",
                        checkedAt = System.currentTimeMillis(),
                    )
                }
            }
        } catch (e: Exception) {
            ServerConnectionStatus(
                state = ConnectionState.OFFLINE,
                message = friendlyNetworkError(e, baseUrl),
                checkedAt = System.currentTimeMillis(),
            )
        }
    }

    suspend fun generate(
        server: ServerProfileEntity,
        rawPrompt: String,
        params: GenerationParams,
        referenceBytes: ByteArray?,
        maskBytes: ByteArray? = null,
    ): Result<GenerationResponse> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(server.baseUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Некорректный адрес сервера: ${server.baseUrl}. Укажите http://IP:PORT")
            )

        val effectivePrompt = params.buildEffectivePrompt(rawPrompt, server.presetEnum)
        val genPath = resolveGeneratePath(server, referenceBytes != null || maskBytes != null)
        val fullUrl = joinUrl(baseUrl, genPath)
        val timeout = server.timeoutSeconds.coerceIn(15, 600).toLong()

        val payloadJson = buildRequestPayload(server, effectivePrompt, params, referenceBytes, maskBytes)
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val reqBuilder = Request.Builder()
            .url(fullUrl)
            .post(payloadJson.toString().toRequestBody(mediaType))
            .header("Accept", "application/json, image/png, */*")

        if (server.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${server.apiKey.trim()}")
        }

        val client = baseClient.newBuilder()
            .readTimeout(timeout, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        val start = System.currentTimeMillis()
        val call = client.newCall(reqBuilder.build())
        activeCall.set(call)

        try {
            call.execute().use { resp ->
                val duration = System.currentTimeMillis() - start
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string()?.take(320).orEmpty()
                    val detail = if (errBody.isNotBlank()) "\n$errBody" else ""
                    return@withContext Result.failure(
                        IOException("Сервер вернул HTTP ${resp.code} (${resp.message})$detail")
                    )
                }

                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                val rawBody = resp.body?.bytes()
                    ?: return@withContext Result.failure(IOException("Пустой ответ от сервера"))

                if (rawBody.isEmpty()) {
                    return@withContext Result.failure(IOException("Сервер вернул пустой файл"))
                }

                val parsed = if (contentType.startsWith("image/") || isPngOrJpeg(rawBody)) {
                    listOf(GeneratedImageBytes(bytes = rawBody, seed = params.seed))
                } else {
                    parseJsonImages(String(rawBody, Charsets.UTF_8), params.seed)
                }

                if (parsed.isEmpty()) {
                    val preview = String(rawBody, Charsets.UTF_8).take(240)
                    return@withContext Result.failure(
                        IOException("В ответе сервера не найдено изображение. Проверьте протокол (${server.protocolEnum.shortName}).\nОтвет: $preview")
                    )
                }

                Result.success(
                    GenerationResponse(
                        images = parsed,
                        effectivePrompt = effectivePrompt,
                        modelLabel = server.name,
                        durationMs = duration,
                    )
                )
            }
        } catch (e: IOException) {
            if (call.isCanceled()) {
                Result.failure(IOException("Генерация остановлена"))
            } else {
                Result.failure(IOException(friendlyNetworkError(e, baseUrl)))
            }
        } catch (e: Exception) {
            Result.failure(IOException(e.message ?: "Неизвестная ошибка при обращении к ПК"))
        } finally {
            activeCall.compareAndSet(call, null)
        }
    }

    private fun resolveGeneratePath(server: ServerProfileEntity, hasRef: Boolean): String {
        val configured = server.generatePath.trim()
        if (server.protocolEnum == ProtocolAdapter.SD_WEBUI && hasRef && configured.contains("txt2img")) {
            return configured.replace("txt2img", "img2img")
        }
        return configured.ifEmpty { server.protocolEnum.defaultPath }
    }

    private fun buildRequestPayload(
        server: ServerProfileEntity,
        prompt: String,
        params: GenerationParams,
        referenceBytes: ByteArray?,
        maskBytes: ByteArray?,
    ): JSONObject {
        val refB64 = referenceBytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
        val maskB64 = maskBytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
        val batchCount = params.effectiveBatchSize()

        return when (server.protocolEnum) {
            ProtocolAdapter.BRIDGE_REST -> JSONObject().apply {
                put("prompt", prompt)
                put("width", params.size)
                put("height", params.size)
                put("steps", params.steps)
                put("guidance_scale", params.guidanceScale.toDouble())
                put("batch_size", batchCount)
                put("transparent_background", params.transparentBg)
                put("mode", params.mode.id)
                put("camera_view", params.cameraView.id)
                if (params.mode == com.example.data.PixelLabMode.ANIMATE) {
                    put("action", params.animationAction.id)
                    put("frames", params.animationFrames)
                }
                if (params.mode == com.example.data.PixelLabMode.ROTATE) {
                    put("directions", params.directionsCount)
                }
                if (params.mode == com.example.data.PixelLabMode.TILESET) {
                    put("tileset_format", params.tilesetFormat.id)
                }
                if (params.negativePrompt.isNotBlank()) {
                    put("negative_prompt", params.negativePrompt.trim())
                }
                if (params.seed != null) {
                    put("seed", params.seed)
                }
                if (server.presetEnum == ServerPresetType.NGENSPRITE) {
                    put("engine", params.engine.ifBlank { server.engine })
                }
                if (server.presetEnum == ServerPresetType.SD15_REDMOND) {
                    put("lora_weight", params.loraWeight.toDouble())
                    put("sampler_name", params.samplerName)
                }
                if (refB64 != null) {
                    put("image_base64", refB64)
                }
                if (maskB64 != null) {
                    put("mask_base64", maskB64)
                }
            }

            ProtocolAdapter.NGENSPRITE_MCP -> JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", System.currentTimeMillis())
                put("method", "tools/call")
                put(
                    "params",
                    JSONObject().apply {
                        put("name", server.mcpToolName.ifBlank { "generate_sprite" })
                        put(
                            "arguments",
                            JSONObject().apply {
                                put("prompt", prompt)
                                put("width", params.size)
                                put("height", params.size)
                                put("steps", params.steps)
                                put("guidance_scale", params.guidanceScale.toDouble())
                                put("engine", params.engine.ifBlank { server.engine })
                                put("transparent", params.transparentBg)
                                put("mode", params.mode.id)
                                put("camera_view", params.cameraView.id)
                                if (params.negativePrompt.isNotBlank()) put("negative_prompt", params.negativePrompt.trim())
                                if (params.seed != null) put("seed", params.seed)
                                if (refB64 != null) put("reference_image", refB64)
                                if (maskB64 != null) put("mask_image", maskB64)
                            },
                        )
                    },
                )
            }

            ProtocolAdapter.SD_WEBUI -> JSONObject().apply {
                val sdPrompt = if (server.presetEnum == ServerPresetType.SD15_REDMOND &&
                    !prompt.lowercase().contains("<lora:pixelartredmond")
                ) {
                    val weightStr = String.format(java.util.Locale.US, "%.2f", params.loraWeight)
                    "$prompt <lora:PixelArtRedmond15V-PixelArt-PIXARFK:$weightStr>"
                } else {
                    prompt
                }
                put("prompt", sdPrompt)
                val neg = params.negativePrompt.trim().ifBlank {
                    if (server.presetEnum == ServerPresetType.SD15_REDMOND) {
                        "blurry, smooth gradients, 3d render, photo, watermark, text"
                    } else ""
                }
                if (neg.isNotBlank()) put("negative_prompt", neg)
                put("width", params.size)
                put("height", params.size)
                put("steps", params.steps)
                put("cfg_scale", params.guidanceScale.toDouble())
                put("sampler_name", params.samplerName)
                put("batch_size", batchCount)
                put("seed", params.seed ?: -1L)
                if (refB64 != null) {
                    put("init_images", JSONArray().put(refB64))
                    put("denoising_strength", 0.65)
                }
                if (maskB64 != null) {
                    put("mask", maskB64)
                    put("inpainting_fill", 1)
                }
            }

            ProtocolAdapter.OPENAI_IMAGES -> JSONObject().apply {
                put("prompt", prompt)
                put("n", batchCount.coerceIn(1, 4))
                put("size", "${params.size}x${params.size}")
                put("response_format", "b64_json")
                if (server.engine.isNotBlank() && server.engine != "auto") {
                    put("model", server.engine)
                }
            }
        }
    }

    private fun parseJsonImages(text: String, requestedSeed: Long?): List<GeneratedImageBytes> {
        val out = mutableListOf<GeneratedImageBytes>()
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()

        // Check JSON-RPC MCP error
        if (root.has("error") && !root.isNull("error")) {
            val errObj = root.optJSONObject("error")
            val msg = errObj?.optString("message") ?: root.optString("error")
            throw IOException("Ошибка MCP: $msg")
        }

        val seedsArray = root.optJSONArray("seeds")
        val rootSeed = if (root.has("seed") && !root.isNull("seed")) root.optLong("seed") else requestedSeed

        // 1. Bridge / A1111 "images" array
        root.optJSONArray("images")?.let { arr ->
            for (i in 0 until arr.length()) {
                val b64 = arr.optString(i)
                decodeBase64Image(b64)?.let { bytes ->
                    val s = if (seedsArray != null && i < seedsArray.length()) {
                        seedsArray.optLong(i)
                    } else {
                        rootSeed?.plus(i)
                    }
                    out.add(GeneratedImageBytes(bytes, s))
                }
            }
        }

        // 2. Single "image_base64" / "image"
        if (out.isEmpty()) {
            val single = root.optString("image_base64").ifBlank { root.optString("image") }
            decodeBase64Image(single)?.let { bytes ->
                out.add(GeneratedImageBytes(bytes, rootSeed))
            }
        }

        // 3. OpenAI "data": [{"b64_json": "..."}]
        if (out.isEmpty()) {
            root.optJSONArray("data")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val b64 = obj.optString("b64_json")
                    decodeBase64Image(b64)?.let { bytes ->
                        out.add(GeneratedImageBytes(bytes, rootSeed?.plus(i)))
                    }
                }
            }
        }

        // 4. MCP JSON-RPC "result.content": [{"type": "image", "data": "..."}]
        if (out.isEmpty()) {
            val resultObj = root.optJSONObject("result")
            val contentArr = resultObj?.optJSONArray("content")
            if (contentArr != null) {
                for (i in 0 until contentArr.length()) {
                    val item = contentArr.optJSONObject(i) ?: continue
                    if (item.optString("type") == "image") {
                        decodeBase64Image(item.optString("data"))?.let { bytes ->
                            out.add(GeneratedImageBytes(bytes, rootSeed?.plus(i)))
                        }
                    } else if (item.optString("type") == "text") {
                        val inner = item.optString("text")
                        if (inner.trimStart().startsWith("{")) {
                            out.addAll(parseJsonImages(inner, rootSeed))
                        }
                    }
                }
            }
        }

        return out
    }

    private fun decodeBase64Image(raw: String): ByteArray? {
        if (raw.isBlank()) return null
        val cleaned = raw.substringAfter("base64,", raw).trim()
        return runCatching { Base64.decode(cleaned, Base64.DEFAULT) }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

    private fun isPngOrJpeg(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val isWebp = bytes.size > 12 && bytes[0] == 'R'.code.toByte() && bytes[8] == 'W'.code.toByte()
        return isPng || isJpg || isWebp
    }

    private fun extractModelHint(body: String): String? {
        val obj = runCatching { JSONObject(body) }.getOrNull() ?: return null
        return obj.optString("model").takeIf { it.isNotBlank() }
            ?: obj.optString("device").takeIf { it.isNotBlank() }
    }

    private fun normalizeBaseUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return runCatching {
            val uri = java.net.URI(withScheme)
            if (uri.host.isNullOrBlank()) null else withScheme
        }.getOrNull()
    }

    private fun joinUrl(base: String, path: String): String {
        val normalizedPath = if (path.startsWith("/")) path else "/$path"
        return base.trimEnd('/') + normalizedPath
    }

    private fun friendlyNetworkError(e: Exception, url: String): String = when (e) {
        is ConnectException -> "Не удалось подключиться к ПК ($url). Проверьте, запущен ли сервер с --host 0.0.0.0 и открыт ли порт."
        is SocketTimeoutException -> "Превышено время ожидания ответа от $url. Модель может долго загружаться или генерировать."
        is UnknownHostException -> "Хост не найден ($url). Проверьте IP-адрес ПК в локальной Wi-Fi сети."
        else -> e.message ?: "Ошибка сети при подключении к $url"
    }
}
