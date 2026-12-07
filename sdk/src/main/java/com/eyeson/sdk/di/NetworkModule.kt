package com.eyeson.sdk.di

import android.os.Build
import com.eyeson.sdk.BuildConfig
import com.eyeson.sdk.network.EyesonRestClient
import com.eyeson.sdk.utils.Logger
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.api.SendingRequest
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.util.AttributeKey
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.decodeCertificatePem
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import io.ktor.client.plugins.logging.Logger as KtorLogger

internal object NetworkModule {

    private val USER_AGENT =
        "eyeson-android-sdk/${BuildConfig.SDK_VERSION} (Android ${Build.VERSION.SDK_INT})"
    private const val WEB_SOCKET_PING_INTERVAL_SECONDS = 5L

    val json: Json by lazy { provideJson() }
    private val okHttpClient: OkHttpClient by lazy { provideOkHttpClient() }
    val httpClient: HttpClient by lazy { provideHttpClient(okHttpClient) }

    private val restClients = ConcurrentHashMap<String, EyesonRestClient>()

    // Cached, as each one derives a client that stays attached to httpClient's engine.
    fun restClient(apiUrl: String): EyesonRestClient {
        return restClients.getOrPut(apiUrl) { EyesonRestClient(httpClient, json, apiUrl) }
    }

    private fun provideJson(): Json {
        return Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            coerceInputValues = true
            encodeDefaults = true
            isLenient = true
        }
    }


    /**
     * PEM file for 'ISRG Root X1' Root certificate (https://letsencrypt.org/certificates/#root-certificates)
     *
     * Needed for Android SDK version <= 25 due to expired certificates.
     * https://blog.cloudflare.com/upcoming-lets-encrypt-certificate-chain-change-and-impact-for-cloudflare-customers
     */
    private val isrgRootX1 = """
        -----BEGIN CERTIFICATE-----
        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
        -----END CERTIFICATE-----
    """.trimIndent().decodeCertificatePem()

    private fun provideOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()

        if (Build.VERSION.SDK_INT <= 25) {
            val certificates = HandshakeCertificates.Builder()
                .addPlatformTrustedCertificates()
                .addTrustedCertificate(isrgRootX1)
                .build()

            builder.sslSocketFactory(certificates.sslSocketFactory(), certificates.trustManager)
        }

        return builder.build()
    }

    private fun provideHttpClient(okHttpClient: OkHttpClient): HttpClient {
        val webSocketClient = okHttpClient.newBuilder()
            .pingInterval(WEB_SOCKET_PING_INTERVAL_SECONDS, TimeUnit.SECONDS)
            .build()

        return HttpClient(OkHttp) {
            engine {
                preconfigured = okHttpClient
                webSocketFactory = webSocketClient
            }
            install(WebSockets)
            install(UserAgent) {
                agent = USER_AGENT
            }
            install(Logging) {
                logger = HttpLogger
                // Ktor's BODY leaves out headers.
                level = if (BuildConfig.DEBUG) LogLevel.ALL else LogLevel.NONE
                sanitizeHeader { it == HttpHeaders.Authorization }
                // Ktor logs a request body as one string, whatever its size, so an image upload
                // could run the app out of memory. Uploads get UploadLogging's log instead.
                filter { request -> !isUpload(request.body) }
            }
            if (BuildConfig.DEBUG) {
                install(UploadLogging)
            }
        }
    }

}

// Top level, so that Logger tags it HttpLogger.
private object HttpLogger : KtorLogger {
    override fun log(message: String) = Logger.d(message)
}

/**
 * Logs the uploads that [Logging] leaves out, like Ktor logs other calls but without the body:
 * the request's URL, method, content type and size, and the response's status.
 */
private val UploadLogging = createClientPlugin("UploadLogging") {
    on(SendingRequest) { request, content ->
        if (!isUpload(content)) {
            return@on
        }
        request.attributes.put(LoggedUpload, Unit)
        val size = content.contentLength?.let { "$it bytes" } ?: "size unknown"
        HttpLogger.log(
            "REQUEST: ${request.url.buildString()}\n" +
                    "METHOD: ${request.method.value}\n" +
                    "BODY Content-Type: ${content.contentType}\n" +
                    "BODY omitted ($size)"
        )
    }
    onResponse { response ->
        if (!response.call.attributes.contains(LoggedUpload)) {
            return@onResponse
        }
        HttpLogger.log(
            "RESPONSE: ${response.status}\n" +
                    "METHOD: ${response.call.request.method.value}\n" +
                    "FROM: ${response.call.request.url}"
        )
    }
}

private val LoggedUpload = AttributeKey<Unit>("LoggedUpload")

private fun isUpload(body: Any): Boolean = body is MultiPartFormDataContent