package com.labix.navirom.data.api

import android.content.Context
import android.util.Log
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * Single OkHttp client for every network call in the app.
 *
 * TLS validation always uses the Android system trust store. A server with a
 * self-signed certificate is accepted only after the user explicitly approved
 * that exact certificate (trust on first approval); there is no
 * "accept any certificate" fallback anywhere in the app.
 */
object HttpClientProvider {
    private const val TAG = "HttpClientProvider"
    private const val PREFS_NAME = "navirom_tls_pins"
    private const val PINS_KEY = "approved_fingerprints"

    /** Lower-case SHA-256 fingerprints (no separators) the user approved. */
    private val approvedFingerprints = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var prefs: android.content.SharedPreferences? = null

    val client: OkHttpClient by lazy { build() }

    /** Loads previously approved certificates. Safe to call more than once. */
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        approvedFingerprints.clear()
        approvedFingerprints.addAll(p.getStringSet(PINS_KEY, emptySet()) ?: emptySet())
    }

    fun build(
        connectTimeoutSeconds: Long = 5,
        readTimeoutSeconds: Long = 30,
        writeTimeoutSeconds: Long = 30
    ): OkHttpClient {
        val systemTrust = systemTrustManager()
        val pinnedTrust = PinnedTrustManager(systemTrust)
        return OkHttpClient.Builder()
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(writeTimeoutSeconds, TimeUnit.SECONDS)
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .sslSocketFactory(contextFor(pinnedTrust), pinnedTrust)
            .hostnameVerifier { hostname, session ->
                // Normal hostname validation everywhere; waived only for the
                // exact certificate the user approved (fingerprint binds it).
                val leaf = try {
                    session.peerCertificates.firstOrNull() as? X509Certificate
                } catch (_: Exception) {
                    null
                }
                val approved = leaf != null && approvedFingerprints.contains(fingerprint(leaf))
                approved || HttpsURLConnection.getDefaultHostnameVerifier().verify(hostname, session)
            }
            .build()
    }

    private fun contextFor(trustManager: X509TrustManager): SSLSocketFactory =
        SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<X509TrustManager>(trustManager), null)
        }.socketFactory

    private fun systemTrustManager(): X509TrustManager {
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(null as KeyStore?)
        return factory.trustManagers
            .filterIsInstance<X509TrustManager>()
            .firstOrNull()
            ?: throw IllegalStateException("System X.509 trust manager unavailable")
    }

    /** SHA-256 fingerprint of a certificate as lower-case hex without separators. */
    fun fingerprint(certificate: X509Certificate): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Human readable fingerprint (AA:BB:CC:…). */
    fun formatFingerprint(fingerprint: String): String =
        fingerprint.chunked(2).joinToString(":").uppercase()

    fun isCertificateApproved(fingerprint: String): Boolean =
        approvedFingerprints.contains(fingerprint.replace(":", "").lowercase())

    /**
     * Remembers a certificate fingerprint the user approved. Only certificates
     * whose fingerprint is stored here can be used with a private/self-signed CA.
     */
    fun approveCertificate(fingerprint: String) {
        val normalized = fingerprint.replace(":", "").trim().lowercase()
        if (normalized.isBlank()) return
        approvedFingerprints.add(normalized)
        persist()
    }

    fun clearApprovedCertificates() {
        approvedFingerprints.clear()
        persist()
    }

    private fun persist() {
        prefs?.edit()?.putStringSet(PINS_KEY, approvedFingerprints.toSet())?.apply()
    }

    /**
     * Reads the certificate currently presented by [host]:[port] without
     * trusting it. Returns the SHA-256 fingerprint, or null when the server
     * cannot be reached. Used by the settings screen so the user can approve
     * the exact certificate the server presents.
     */
    fun fetchServerCertificateFingerprint(host: String, port: Int, timeoutMs: Int = 4000): String? {
        return try {
            val socket = SSLContext.getInstance("TLS").socketFactory
                .createSocket(host, port) as SSLSocket
            socket.use {
                it.soTimeout = timeoutMs
                it.startHandshake()
                val cert = it.session.peerCertificates.firstOrNull() as? X509Certificate ?: return null
                fingerprint(cert)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not read certificate from $host:$port: ${e.message}")
            null
        }
    }

    private class PinnedTrustManager(
        private val delegate: X509TrustManager
    ) : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            delegate.checkClientTrusted(chain, authType)
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            if (chain.isNullOrEmpty()) throw CertificateException("Empty certificate chain")
            try {
                delegate.checkServerTrusted(chain, authType)
            } catch (systemRejection: CertificateException) {
                // Private CA / self-signed: accepted only when this exact leaf
                // certificate was approved by the user.
                val leafFingerprint = fingerprint(chain[0])
                if (!approvedFingerprints.contains(leafFingerprint)) throw systemRejection
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = delegate.acceptedIssuers
    }
}

/** Removes credentials and tokens from URLs before they reach logs/diagnostics. */
object UrlRedaction {
    fun redact(url: String): String {
        if (url.isBlank()) return url
        val queryStart = url.indexOf('?')
        val withoutQuery = if (queryStart >= 0) url.substring(0, queryStart) else url
        val fragmentStart = withoutQuery.indexOf('#')
        return if (fragmentStart >= 0) withoutQuery.substring(0, fragmentStart) else withoutQuery
    }
}
