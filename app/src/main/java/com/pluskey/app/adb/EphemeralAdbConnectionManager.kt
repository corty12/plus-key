package com.pluskey.app.adb

import android.content.Context
import android.os.Build
import com.pluskey.app.util.PermissionChecker
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.BufferedReader
import java.io.InputStreamReader
import java.math.BigInteger
import java.net.Inet4Address
import java.net.InetAddress
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.util.Date
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Ephemeral, in-memory ADB connection manager used strictly once during on-device
 * Wireless Debugging setup to grant `android.permission.READ_LOGS` to Plus Key.
 *
 * The generated RSA-2048 key pair and self-signed certificate are never written to disk
 * and are discarded immediately after the command completes.
 */
class EphemeralAdbConnectionManager private constructor(
    private val privateKeyValue: PrivateKey,
    private val certificateValue: Certificate,
) : AbsAdbConnectionManager() {

    init {
        setApi(Build.VERSION.SDK_INT)
    }

    override fun getPrivateKey(): PrivateKey = privateKeyValue

    override fun getCertificate(): Certificate = certificateValue

    override fun getDeviceName(): String = "PlusKeySetup"

    fun grantReadLogs(
        context: Context,
        pairHost: String,
        pairPort: Int,
        pairingCode: String,
        connectHost: String?,
        connectPort: Int?,
        onProgress: (String) -> Unit,
    ): Result<String> {
        val cleanCode = pairingCode.filter { it.isDigit() }
        if (cleanCode.length != 6) {
            return Result.failure(
                IllegalArgumentException("Pairing code must be 6 digits."),
            )
        }

        val executor = Executors.newSingleThreadExecutor()
        val future = executor.submit<Result<String>> {
            executeGrantFlow(
                context = context,
                pairHost = normalizeHost(pairHost),
                pairPort = pairPort,
                cleanCode = cleanCode,
                connectHost = connectHost?.let(::normalizeHost),
                connectPort = connectPort,
                onProgress = onProgress,
            )
        }

        return try {
            future.get(OVERALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        } catch (_: TimeoutException) {
            future.cancel(true)
            Result.failure(
                IllegalStateException(
                    "Wireless Debugging timed out. Make sure the \"Pair device with pairing code\" " +
                        "dialog is still open on screen and try again.",
                ),
            )
        } catch (t: Throwable) {
            val cause = t.cause ?: t
            val detail = cause.localizedMessage?.takeIf { it.isNotBlank() } ?: cause.javaClass.simpleName
            Result.failure(IllegalStateException("Wireless ADB failed: $detail", cause))
        } finally {
            executor.shutdownNow()
        }
    }

    private fun executeGrantFlow(
        context: Context,
        pairHost: String,
        pairPort: Int,
        cleanCode: String,
        connectHost: String?,
        connectPort: Int?,
        onProgress: (String) -> Unit,
    ): Result<String> {
        return try {
            onProgress("Pairing with Wireless Debugging (port $pairPort)…")
            val paired = pairWithTimeout(pairHost, pairPort, cleanCode)
            if (!paired) {
                return Result.failure(
                    IllegalStateException(
                        "Pairing failed. Check the 6-digit code and keep the pairing dialog open.",
                    ),
                )
            }

            onProgress("Connecting to local ADB daemon…")
            val connected = connectWithFallback(context, connectHost, connectPort)
            if (!connected) {
                return Result.failure(
                    IllegalStateException(
                        "Paired, but could not connect to Wireless Debugging. Make sure Wireless Debugging stays ON and try again.",
                    ),
                )
            }

            onProgress("Granting READ_LOGS permission…")
            val command = "pm grant ${context.packageName} android.permission.READ_LOGS"
            val output = executeShellCommand(command)

            // Give Android PackageManager a brief moment to propagate the grant.
            if (!PermissionChecker.hasReadLogs(context)) {
                Thread.sleep(300)
            }

            if (PermissionChecker.hasReadLogs(context)) {
                Result.success(
                    "READ_LOGS granted! You can turn Wireless Debugging off now.",
                )
            } else {
                val hint = buildColorOsErrorHint(output)
                Result.failure(IllegalStateException(hint))
            }
        } catch (t: Throwable) {
            val detail = t.localizedMessage?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
            Result.failure(IllegalStateException("Wireless ADB failed: $detail", t))
        } finally {
            try {
                disconnect()
            } catch (_: Throwable) {
                // Ignore disconnect cleanup errors.
            }
            try {
                close()
            } catch (_: Throwable) {
                // Ignore close cleanup errors.
            }
        }
    }

    private fun pairWithTimeout(host: String, port: Int, code: String): Boolean {
        val candidates = listOf(host, "127.0.0.1").distinct()
        var lastError: Throwable? = null

        for (candidateHost in candidates) {
            val worker = Executors.newSingleThreadExecutor()
            val future = worker.submit<Boolean> {
                pair(candidateHost, port, code)
            }
            try {
                return future.get(PAIR_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            } catch (e: TimeoutException) {
                future.cancel(true)
                lastError = IllegalStateException(
                    "Timed out connecting to $candidateHost:$port",
                    e,
                )
            } catch (t: Throwable) {
                lastError = t.cause ?: t
            } finally {
                worker.shutdownNow()
            }
        }

        if (lastError != null) {
            throw lastError
        }
        return false
    }

    private fun connectWithFallback(
        context: Context,
        connectHost: String?,
        connectPort: Int?,
    ): Boolean {
        if (connectPort != null && connectPort > 0) {
            val hosts = listOfNotNull(connectHost, "127.0.0.1").distinct()
            for (h in hosts) {
                try {
                    if (connect(h, connectPort)) {
                        return true
                    }
                } catch (_: Throwable) {
                    // Try next host or mDNS auto-connect.
                }
            }
        }
        return try {
            autoConnect(context, 10_000L)
        } catch (_: Throwable) {
            false
        }
    }

    private fun executeShellCommand(command: String): String {
        val stream = openStream("shell:$command")
        return stream.use { adbStream ->
            BufferedReader(InputStreamReader(adbStream.openInputStream())).use { reader ->
                val sb = StringBuilder()
                var line = reader.readLine()
                while (line != null) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(line)
                    line = reader.readLine()
                }
                sb.toString().trim()
            }
        }
    }

    companion object {
        private const val PAIR_TIMEOUT_SECONDS = 10L
        private const val OVERALL_TIMEOUT_SECONDS = 25L

        fun create(): EphemeralAdbConnectionManager {
            val keyPairGenerator = KeyPairGenerator.getInstance("RSA")
            keyPairGenerator.initialize(2048, SecureRandom())
            val keyPair = keyPairGenerator.generateKeyPair()

            val now = System.currentTimeMillis()
            val notBefore = Date(now - 60_000L)
            val notAfter = Date(now + 24L * 60L * 60L * 1000L)
            val serial = BigInteger(64, SecureRandom()).abs()
            val subject = X500Name("CN=Plus Key One-Time Setup")

            val certBuilder = JcaX509v3CertificateBuilder(
                subject,
                serial,
                notBefore,
                notAfter,
                subject,
                keyPair.public,
            )
            val signer = JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private)
            val cert = JcaX509CertificateConverter().getCertificate(certBuilder.build(signer))

            return EphemeralAdbConnectionManager(
                privateKeyValue = keyPair.private,
                certificateValue = cert,
            )
        }

        internal fun normalizeHost(rawHost: String): String {
            val stripped = rawHost.trim().substringBefore('%')
            if (stripped.isEmpty()) return "127.0.0.1"
            return try {
                val addr = InetAddress.getByName(stripped)
                if (addr is Inet4Address) {
                    addr.hostAddress ?: "127.0.0.1"
                } else {
                    // Prefer loopback IPv4 when mDNS returns a scoped/link-local IPv6 address.
                    "127.0.0.1"
                }
            } catch (_: Throwable) {
                stripped
            }
        }

        internal fun buildColorOsErrorHint(shellOutput: String): String {
            val lower = shellOutput.lowercase()
            return if (
                lower.contains("grant_runtime_permissions") ||
                lower.contains("securityexception") ||
                lower.contains("permission") ||
                lower.contains("denied")
            ) {
                "ColorOS blocked pm grant. In Developer Options, turn ON \"Disable permission monitoring\" " +
                    "(or \"Disable system optimisation\") and try again."
            } else if (shellOutput.isNotBlank()) {
                "Command ran but READ_LOGS was not granted: $shellOutput"
            } else {
                "READ_LOGS was not granted. In Developer Options, enable \"Disable permission monitoring\" and try again."
            }
        }
    }
}
