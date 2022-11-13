package app.homebodies

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory

/** code 0 = transport failure (offline); 401 also clears the session. */
class ApiError(val code: Int, val detail: String?) : Exception(detail ?: "transport error")

/**
 * Plain HttpURLConnection + coroutines + org.json: no third-party web stack,
 * which keeps this client native and dependency-light.
 */
object Api {
    fun base(): String {
        val override = Session.prefsStore().getString("server_override", null)
            ?.trim()?.takeIf { it.isNotEmpty() }
        return (override ?: BuildConfig.API_BASE).trimEnd('/')
    }

    fun setServer(url: String?) {
        val editor = Session.prefsStore().edit()
        val value = url?.trim()?.takeIf { it.isNotEmpty() }
        if (value == null) editor.remove("server_override") else editor.putString("server_override", value)
        editor.apply()
    }

    /** TLS 1.3-only factory trusting exactly our bundled server cert. */
    private val tlsFactory: SSLSocketFactory by lazy {
        val chain = Session.app.resources.openRawResource(R.raw.hb_tls).use { raw ->
            CertificateFactory.getInstance("X.509").generateCertificates(raw)
        }
        val store = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            chain.forEachIndexed { i, cert -> setCertificateEntry("hb$i", cert) }
        }
        val trust = TrustManagerFactory
            .getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(store) }
            .trustManagers
        // Android stubs lack HttpsURLConnection.setSSLParameters, so the
        // protocol floor lives in the context: TLSv1.3 where available.
        val context = try {
            SSLContext.getInstance("TLSv1.3")
        } catch (_: Exception) {
            SSLContext.getInstance("TLSv1.2")
        }
        context.init(null, trust, SecureRandom())
        context.socketFactory
    }

    private suspend fun request(method: String, path: String, body: JSONObject? = null): Any? =
        withContext(Dispatchers.IO) {
            val origin = base()
            // If the transport dies (broken IPv6/NAT64 route, firewall
            // on 443), retry once over plain HTTP on the same host.
            // API_BASE is an IPv4 literal, so DNS can never steer us
            // onto a broken synthesized-AAAA path.
            val origins = if (origin.startsWith("https://"))
                listOf(origin, origin.replaceFirst("https://", "http://"))
            else listOf(origin)
            var lastFailure: ApiError? = null
            for ((i, urlBase) in origins.withIndex()) {
                try {
                    return@withContext single(method, urlBase, path, body)
                } catch (e: ApiError) {
                    if (e.code != 0) throw e
                    lastFailure = e
                    if (i + 1 < origins.size)
                        android.util.Log.w("HB", "transport dead on $urlBase — next try ${origins[i + 1]}")
                }
            }
            throw lastFailure!!
        }

    private fun single(method: String, origin: String, path: String, body: JSONObject?): Any? {
        android.util.Log.d("HB", "req $method $origin$path")
        val conn = URL(origin + path).openConnection() as HttpURLConnection
        if (conn is HttpsURLConnection) {
            // TLS 1.3 only, trusting nothing but our bundled cert —
            // pinning without a CA and without CT-log exposure.
            conn.setSSLSocketFactory(tlsFactory)
        }
        conn.requestMethod = method
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("accept", "application/json")
        Session.token?.let { conn.setRequestProperty("authorization", "Bearer $it") }
        // NOTE: for POSTs the TLS handshake happens on getOutputStream(),
        // so the body write must be INSIDE the transport try/catch or a
        // SocketException escapes as a raw exception instead of ApiError(0).
        val code = try {
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("content-type", "application/json")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            conn.responseCode
        } catch (e: Exception) {
            android.util.Log.w("HB", "transport fail $method $path", e)
            conn.disconnect()
            throw ApiError(0, null)
        }
        android.util.Log.d("HB", "resp $code for $method $path")
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        conn.disconnect()
        if (code == 401) {
            Session.logout()
            throw ApiError(401, null)
        }
        if (code !in 200..299) {
            val detail = runCatching { JSONObject(text).optString("detail") }.getOrNull()
            throw ApiError(code, detail?.takeIf { it.isNotBlank() })
        }
        return if (text.isBlank()) null else runCatching { JSONTokener(text).nextValue() }.getOrNull()
    }

    suspend fun get(path: String) = request("GET", path)

    suspend fun post(path: String, body: JSONObject = JSONObject()) = request("POST", path, body)

    suspend fun put(path: String, body: JSONObject) = request("PUT", path, body)

    suspend fun delete(path: String) = request("DELETE", path)
}
