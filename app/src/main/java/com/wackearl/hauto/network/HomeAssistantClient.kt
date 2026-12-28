package com.wackearl.hauto.network

import com.wackearl.hauto.R
import com.wackearl.hauto.text.TextSource
import com.wackearl.hauto.config.HaEntitySummary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

sealed interface HaResult<out T> {
    data class Success<T>(val data: T) : HaResult<T>
    data class Error(
        val message: String,
        val httpCode: Int? = null,
        val failedBeforeSend: Boolean = false,
    ) : HaResult<Nothing>
}

class HomeAssistantClient(
    private val texts: TextSource,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    @Serializable
    private data class ServicePayload(
        @SerialName("entity_id") val entityId: String,
    )

    private val json = Json { encodeDefaults = true }

    suspend fun testConnection(
        primaryUrl: String,
        fallbackUrl: String?,
        token: String,
    ): HaResult<Unit> = executeWithFallback(
        primaryUrl = primaryUrl,
        fallbackUrl = fallbackUrl,
        token = token,
        requestBuilder = { baseUrl ->
            Request.Builder()
                .url("${baseUrl.trimEnd('/')}/api/")
                .get()
                .build()
        },
        responseParser = { Unit },
    )

    suspend fun callService(
        primaryUrl: String,
        fallbackUrl: String?,
        token: String,
        domain: String,
        service: String,
        entityId: String,
    ): HaResult<Unit> {
        val bodyJson = json.encodeToString(ServicePayload(entityId = entityId))
        return executeWithFallback(
            primaryUrl = primaryUrl,
            fallbackUrl = fallbackUrl,
            token = token,
            requestBuilder = { baseUrl ->
                Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/api/services/$domain/$service")
                    .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            },
            responseParser = { Unit },
        )
    }

    suspend fun getState(
        primaryUrl: String,
        fallbackUrl: String?,
        token: String,
        entityId: String,
    ): HaResult<HaEntitySummary> = executeWithFallback(
        primaryUrl = primaryUrl,
        fallbackUrl = fallbackUrl,
        token = token,
        requestBuilder = { baseUrl ->
            Request.Builder()
                .url("${baseUrl.trimEnd('/')}/api/states/$entityId")
                .get()
                .build()
        },
        responseParser = { bodyStream ->
            val raw = bodyStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            HaStatesStreamParser.parseSingleState(raw)
                ?: throw IOException(texts.get(R.string.error_invalid_status_response))
        },
    )

    suspend fun getAllStates(
        primaryUrl: String,
        fallbackUrl: String?,
        token: String,
    ): HaResult<List<HaEntitySummary>> = executeWithFallback(
        primaryUrl = primaryUrl,
        fallbackUrl = fallbackUrl,
        token = token,
        requestBuilder = { baseUrl ->
            Request.Builder()
                .url("${baseUrl.trimEnd('/')}/api/states")
                .get()
                .build()
        },
        responseParser = { bodyStream ->
            HaStatesStreamParser.parseAllowedStates(bodyStream)
        },
    )

    private suspend fun <T> executeWithFallback(
        primaryUrl: String,
        fallbackUrl: String?,
        token: String,
        requestBuilder: (String) -> Request,
        responseParser: (java.io.InputStream) -> T,
    ): HaResult<T> = withContext(ioDispatcher) {
        if (primaryUrl.isBlank()) {
            return@withContext HaResult.Error(
                message = texts.get(R.string.error_no_connection),
                failedBeforeSend = true,
            )
        }
        if (token.isBlank()) {
            return@withContext HaResult.Error(
                message = texts.get(R.string.error_invalid_token),
                httpCode = 401,
            )
        }

        val primaryResult = executeSingle(primaryUrl, token, requestBuilder, responseParser)
        val cleanFallback = fallbackUrl?.trim().orEmpty()
        if (primaryResult is HaResult.Error && primaryResult.failedBeforeSend && cleanFallback.isNotEmpty()) {
            return@withContext executeSingle(cleanFallback, token, requestBuilder, responseParser)
        }
        primaryResult
    }

    private fun <T> executeSingle(
        baseUrl: String,
        token: String,
        requestBuilder: (String) -> Request,
        responseParser: (java.io.InputStream) -> T,
    ): HaResult<T> {
        val requestSent = AtomicBoolean(false)
        val callClient = httpClient.newBuilder()
            .eventListener(
                object : EventListener() {
                    override fun requestHeadersStart(call: Call) {
                        requestSent.set(true)
                    }
                },
            )
            .build()

        val request = requestBuilder(baseUrl)
            .newBuilder()
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()

        return try {
            callClient.newCall(request).execute().use { response ->
                val code = response.code
                when {
                    code in 200..299 -> {
                        val body = response.body
                        val parsed = body.byteStream().use { stream -> responseParser(stream) }
                        HaResult.Success(parsed)
                    }

                    code == 401 || code == 403 -> HaResult.Error(
                        message = texts.get(R.string.error_invalid_token),
                        httpCode = code,
                    )

                    else -> HaResult.Error(
                        message = texts.get(R.string.error_http, code),
                        httpCode = code,
                    )
                }
            }
        } catch (_: IOException) {
            if (requestSent.get()) {
                HaResult.Error(
                    message = texts.get(R.string.error_unclear_state),
                    failedBeforeSend = false,
                )
            } else {
                HaResult.Error(
                    message = texts.get(R.string.error_no_connection),
                    failedBeforeSend = true,
                )
            }
        } catch (_: Exception) {
            HaResult.Error(
                message = texts.get(R.string.error_unclear_state),
                failedBeforeSend = false,
            )
        }
    }

    companion object {

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }
}
