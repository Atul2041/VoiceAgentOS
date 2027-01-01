package com.voiceagent.os.core.license

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Base64
import com.voiceagent.os.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class LicenseStatus {
    LOCKED,          // Fresh install: no active key and trial not started
    TRIAL_ACTIVE,    // 24-hour free trial running
    TRIAL_EXPIRED,   // 24-hour trial ended
    LICENSED,        // Valid ECDSA P-256 signed key active
    KEY_EXPIRED,     // Signed key expired
    REVOKED,         // Remotely revoked via GitHub Actions Workflow A
    TAMPERED         // APK repackaging cert mismatch or clock rollback / prefs tamper
}

data class LicenseUiState(
    val status: LicenseStatus = LicenseStatus.LOCKED,
    val deviceCode: String = "",
    val planLabel: String = "",
    val expiryLabel: String = "",
    val remainingTrialText: String = "",
    val trialAlreadyUsed: Boolean = false,
    val message: String = "",
    val certVerified: Boolean = true,
    val clockVerified: Boolean = true,
    val isSyncing: Boolean = false,
    val isUnlocked: Boolean = false
)

/**
 * Offline Asymmetric ECDSA P-256 License Engine + GitHub Workflow A Auto-Fetch & Revoke
 * + Multi-Layer Anti-Tamper Firewall.
 */
object AuraLicenseManager {

    // Configure later when ready (kept blank per owner request)
    const val LICENSE_CONTACT_URL = ""

    private const val GITHUB_LICENSES_BASE_URL =
        "https://raw.githubusercontent.com/Atul2041/VoiceAgentOS/main/licenses"

    private const val PREFS = "aura_license_vault"
    private const val KEY_LICENSE = "lic_token"
    private const val KEY_TRIAL_START = "tr_start"
    private const val KEY_MAX_SEEN = "clk_max"
    private const val KEY_SEAL = "vault_hmac"
    private const val KEY_TRIAL_USED = "tr_used"
    private const val KEY_REVOKED = "remote_revoked"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val TRIAL_DURATION_MS = 24L * 60L * 60L * 1000L
    private const val CLOCK_TOLERANCE_MS = 5L * 60L * 1000L
    private const val MS_PER_DAY = 24L * 60L * 60L * 1000L

    // Official ECDSA P-256 SPKI Public Key (Private Key lives strictly offline outside git)
    private const val PUBLIC_KEY_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEDk9zUBPDe/cHtf6CTSLn+wE9tCD0Eh3S6+pVbW0DGddc2YbYjzmU7h4330YqsplyqzrQ30BRFXZLp17GrXX/ow=="

    // SHA-256 fingerprint of official voiceagent-release.jks certificate
    private const val EXPECTED_CERT_SHA256 =
        "0a0f11b422a6ad029fa3f5c4e71dac2f91215ba3c38499622b6f1e8f93d92a04"

    private val _state = MutableStateFlow(LicenseUiState())
    val state: StateFlow<LicenseUiState> = _state.asStateFlow()

    @SuppressLint("HardwareIds")
    fun getDeviceCode(context: Context): String {
        val raw = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "UNKNOWN_DEVICE" }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("AURA-DEV-BIND-v1:$raw".toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02X".format(it) }.take(12)
        return "${hex.substring(0, 4)}-${hex.substring(4, 8)}-${hex.substring(8, 12)}"
    }

    /** Matches `.github/workflows/issue-license.yml` hashed filename so raw Device Codes stay private. */
    fun getPublicLicenseHash(context: Context): String {
        val code = getDeviceCode(context).uppercase(Locale.US)
        return MessageDigest.getInstance("SHA-256")
            .digest("AURA-PUB-v1:$code".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledCertSha256(context: Context): String = runCatching {
        val pm = context.packageManager
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signers = info.signingInfo?.apkContentsSigners
            signers?.firstOrNull()?.toByteArray()
        } else {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return@runCatching ""
        MessageDigest.getInstance("SHA-256").digest(certBytes)
            .joinToString("") { "%02x".format(it) }
    }.getOrDefault("")

    private fun isCertAuthentic(context: Context): Boolean {
        if (BuildConfig.DEBUG) return true
        val installed = getInstalledCertSha256(context)
        return installed.isNotBlank() && installed.equals(EXPECTED_CERT_SHA256, ignoreCase = true)
    }

    private fun computeVaultHmac(
        context: Context,
        license: String,
        trialStart: Long,
        maxSeen: Long,
        trialUsed: Boolean,
        remoteRevoked: Boolean
    ): String {
        val device = getDeviceCode(context)
        val cert = getInstalledCertSha256(context).take(16)
        val secret = "AURA-FW-v1|$device|$cert".toByteArray(Charsets.UTF_8)
        val data = "$license|$trialStart|$maxSeen|$trialUsed|$remoteRevoked".toByteArray(Charsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(secret, "HmacSHA256"))
        }
        return mac.doFinal(data).joinToString("") { "%02x".format(it) }
    }

    private fun saveVault(
        context: Context,
        license: String,
        trialStart: Long,
        maxSeen: Long,
        trialUsed: Boolean,
        remoteRevoked: Boolean = false
    ) {
        val seal = computeVaultHmac(context, license, trialStart, maxSeen, trialUsed, remoteRevoked)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_LICENSE, license)
            .putLong(KEY_TRIAL_START, trialStart)
            .putLong(KEY_MAX_SEEN, maxSeen)
            .putBoolean(KEY_TRIAL_USED, trialUsed)
            .putBoolean(KEY_REVOKED, remoteRevoked)
            .putString(KEY_SEAL, seal)
            .apply()
    }

    private data class ParsedLicense(
        val device: String,
        val expiryEpochDay: Long, // 0 = lifetime
        val plan: String
    )

    private fun verifyEcdsaLicenseKey(context: Context, rawKey: String): Result<ParsedLicense> = runCatching {
        val clean = rawKey.trim().replace(Regex("\\s+"), "")
        val parts = clean.split(".")
        require(parts.size == 3 && parts[0] == "AURA1") {
            "अमान्य License Key फ़ॉर्मेट। (AURA1.xxx.yyy होना चाहिए)"
        }
        val payloadBytes = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val sigBytes = Base64.decode(parts[2], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

        val pubBytes = Base64.decode(PUBLIC_KEY_B64, Base64.DEFAULT)
        val pubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(pubBytes))
        val verifier = Signature.getInstance("SHA256withECDSA").apply {
            initVerify(pubKey)
            update(payloadBytes)
        }
        require(verifier.verify(sigBytes)) { "License Key का डिजिटल सिग्नेचर अमान्य है!" }

        val payloadStr = String(payloadBytes, Charsets.UTF_8)
        val fields = payloadStr.split("|")
        require(fields.size == 4 && fields[0] == "v1") { "License Key पेलोड अमान्य है।" }
        val targetDevice = fields[1].trim().uppercase(Locale.US)
        val expiryDay = fields[2].toLongOrNull() ?: throw IllegalArgumentException("Expiry अमान्य है।")
        val plan = fields[3].trim().ifBlank { "PRO" }

        val thisDevice = getDeviceCode(context).uppercase(Locale.US)
        require(targetDevice == "ALL" || targetDevice == thisDevice) {
            "यह Key किसी दूसरे फोन ($targetDevice) के लिए बनी है। आपका Code: $thisDevice"
        }
        ParsedLicense(targetDevice, expiryDay, plan)
    }

    /** Evaluates all firewall layers and updates live `state`. */
    fun refreshStatus(context: Context): LicenseUiState {
        val deviceCode = getDeviceCode(context)
        val certOk = isCertAuthentic(context)
        if (!certOk) {
            val blocked = LicenseUiState(
                status = LicenseStatus.TAMPERED,
                deviceCode = deviceCode,
                certVerified = false,
                clockVerified = true,
                isUnlocked = false,
                message = "Firewall Alert: इस APK का सिग्नेचर बदला गया है। कृपया केवल आधिकारिक AURA AI इंस्टॉल करें।"
            )
            _state.value = blocked
            return blocked
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val storedKey = prefs.getString(KEY_LICENSE, "").orEmpty()
        val trialStart = prefs.getLong(KEY_TRIAL_START, 0L)
        val storedMaxSeen = prefs.getLong(KEY_MAX_SEEN, 0L)
        val trialUsed = prefs.getBoolean(KEY_TRIAL_USED, false)
        val remoteRevoked = prefs.getBoolean(KEY_REVOKED, false)
        val storedSeal = prefs.getString(KEY_SEAL, "").orEmpty()

        val hasExistingState = storedKey.isNotBlank() || trialStart > 0L || trialUsed || remoteRevoked || storedSeal.isNotBlank()
        val sealOk = !hasExistingState || storedSeal == computeVaultHmac(context, storedKey, trialStart, storedMaxSeen, trialUsed, remoteRevoked)

        if (sealOk && remoteRevoked) {
            val revState = LicenseUiState(
                status = LicenseStatus.REVOKED,
                deviceCode = deviceCode,
                planLabel = "Revoked",
                expiryLabel = "Disabled",
                trialAlreadyUsed = true,
                certVerified = true,
                clockVerified = true,
                isUnlocked = false,
                message = "यह लाइसेंस एडमिन द्वारा निरस्त (Revoked) कर दिया गया है।"
            )
            _state.value = revState
            return revState
        }

        val now = System.currentTimeMillis()
        val clockOk = storedMaxSeen == 0L || (now + CLOCK_TOLERANCE_MS) >= storedMaxSeen
        val nextMaxSeen = if (now > storedMaxSeen) now else storedMaxSeen

        // 1. Always re-verify stored ECDSA key mathematically
        if (storedKey.isNotBlank()) {
            val parsedRes = verifyEcdsaLicenseKey(context, storedKey)
            if (parsedRes.isSuccess) {
                val parsed = parsedRes.getOrThrow()
                if (parsed.expiryEpochDay == 0L) {
                    saveVault(context, storedKey, trialStart, nextMaxSeen, trialUsed)
                    val okState = LicenseUiState(
                        status = LicenseStatus.LICENSED,
                        deviceCode = deviceCode,
                        planLabel = if (parsed.device == "ALL") "${parsed.plan} (Master)" else parsed.plan,
                        expiryLabel = "Lifetime Active",
                        trialAlreadyUsed = trialUsed,
                        certVerified = true,
                        clockVerified = true,
                        isUnlocked = true,
                        message = "लाइसेंस सक्रिय है (${parsed.plan})"
                    )
                    _state.value = okState
                    return okState
                } else {
                    if (!clockOk) {
                        val clkState = LicenseUiState(
                            status = LicenseStatus.TAMPERED,
                            deviceCode = deviceCode,
                            planLabel = parsed.plan,
                            trialAlreadyUsed = trialUsed,
                            certVerified = true,
                            clockVerified = false,
                            isUnlocked = false,
                            message = "Firewall Alert: फोन की तारीख/समय पीछे किया गया है। सही समय सेट करें।"
                        )
                        _state.value = clkState
                        return clkState
                    }
                    val todayEpochDay = now / MS_PER_DAY
                    if (todayEpochDay <= parsed.expiryEpochDay) {
                        val expDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                            .format(Date(parsed.expiryEpochDay * MS_PER_DAY))
                        saveVault(context, storedKey, trialStart, nextMaxSeen, trialUsed)
                        val okState = LicenseUiState(
                            status = LicenseStatus.LICENSED,
                            deviceCode = deviceCode,
                            planLabel = parsed.plan,
                            expiryLabel = "Valid till $expDate",
                            trialAlreadyUsed = trialUsed,
                            certVerified = true,
                            clockVerified = true,
                            isUnlocked = true,
                            message = "लाइसेंस सक्रिय है — $expDate तक।"
                        )
                        _state.value = okState
                        return okState
                    } else {
                        saveVault(context, storedKey, trialStart, nextMaxSeen, trialUsed)
                        val expState = LicenseUiState(
                            status = LicenseStatus.KEY_EXPIRED,
                            deviceCode = deviceCode,
                            planLabel = parsed.plan,
                            expiryLabel = "Expired",
                            trialAlreadyUsed = trialUsed,
                            certVerified = true,
                            clockVerified = true,
                            isUnlocked = false,
                            message = "आपकी License Key की वैधता समाप्त हो गई है। नई Key डालें।"
                        )
                        _state.value = expState
                        return expState
                    }
                }
            }
        }

        // 2. Check HMAC vault integrity & clock tampering for trial
        if (!sealOk) {
            val tamperState = LicenseUiState(
                status = LicenseStatus.TAMPERED,
                deviceCode = deviceCode,
                trialAlreadyUsed = true,
                certVerified = true,
                clockVerified = clockOk,
                isUnlocked = false,
                message = "Firewall Alert: लोकल लाइसेंस डेटा के साथ छेड़छाड़ मिली। कृपया असली License Key डालें।"
            )
            _state.value = tamperState
            return tamperState
        }

        if (trialStart > 0L) {
            if (!clockOk) {
                val clkState = LicenseUiState(
                    status = LicenseStatus.TAMPERED,
                    deviceCode = deviceCode,
                    trialAlreadyUsed = true,
                    certVerified = true,
                    clockVerified = false,
                    isUnlocked = false,
                    message = "Firewall Alert: ट्रायल बढ़ाने के लिए समय पीछे किया गया है। सही समय सेट करें या Key डालें।"
                )
                _state.value = clkState
                return clkState
            }
            val elapsed = now - trialStart
            if (elapsed in 0 until TRIAL_DURATION_MS) {
                val remMs = TRIAL_DURATION_MS - elapsed
                val hrs = remMs / (60L * 60L * 1000L)
                val mins = (remMs % (60L * 60L * 1000L)) / (60L * 1000L)
                saveVault(context, storedKey, trialStart, nextMaxSeen, true)
                val trialState = LicenseUiState(
                    status = LicenseStatus.TRIAL_ACTIVE,
                    deviceCode = deviceCode,
                    planLabel = "24-Hour Free Trial",
                    expiryLabel = "${hrs}h ${mins}m left",
                    remainingTrialText = "${hrs} घंटे ${mins} मिनट बाकी",
                    trialAlreadyUsed = true,
                    certVerified = true,
                    clockVerified = true,
                    isUnlocked = true,
                    message = "24 घंटे का मुफ़्त ट्रायल सक्रिय है (${hrs}h ${mins}m बाकी)।"
                )
                _state.value = trialState
                return trialState
            } else {
                saveVault(context, storedKey, trialStart, nextMaxSeen, true)
                val expiredState = LicenseUiState(
                    status = LicenseStatus.TRIAL_EXPIRED,
                    deviceCode = deviceCode,
                    planLabel = "Trial Ended",
                    expiryLabel = "Expired",
                    trialAlreadyUsed = true,
                    certVerified = true,
                    clockVerified = true,
                    isUnlocked = false,
                    message = "24 घंटे का मुफ़्त ट्रायल पूरा हो चुका है। जारी रखने के लिए License Key डालें।"
                )
                _state.value = expiredState
                return expiredState
            }
        }

        // 3. Fresh install — locked until user activates Key or starts 24h Free Trial
        val fresh = LicenseUiState(
            status = LicenseStatus.LOCKED,
            deviceCode = deviceCode,
            planLabel = "Not Activated",
            trialAlreadyUsed = trialUsed,
            certVerified = true,
            clockVerified = true,
            isUnlocked = false,
            message = "AURA AI शुरू करने के लिए License Key डालें या 24 घंटे का मुफ़्त ट्रायल चालू करें।"
        )
        _state.value = fresh
        return fresh
    }

    fun startFreeTrial24h(context: Context): Result<String> {
        val current = refreshStatus(context)
        if (!current.certVerified) {
            return Result.failure(IllegalStateException("APK सिग्नेचर अमान्य है।"))
        }
        if (current.trialAlreadyUsed) {
            return Result.failure(IllegalStateException("इस फोन पर 24 घंटे का ट्रायल पहले ही उपयोग किया जा चुका है।"))
        }
        val now = System.currentTimeMillis()
        saveVault(context, "", now, now, true)
        refreshStatus(context)
        return Result.success("24 घंटे का मुफ़्त ट्रायल शुरू हो गया!")
    }

    fun activateKey(context: Context, rawKey: String): Result<String> {
        if (!isCertAuthentic(context)) {
            return Result.failure(IllegalStateException("APK सिग्नेचर अमान्य है — आधिकारिक AURA AI उपयोग करें।"))
        }
        val parsed = verifyEcdsaLicenseKey(context, rawKey).getOrElse { return Result.failure(it) }
        val now = System.currentTimeMillis()
        if (parsed.expiryEpochDay != 0L && (now / MS_PER_DAY) > parsed.expiryEpochDay) {
            return Result.failure(IllegalStateException("यह License Key पहले ही एक्सपायर हो चुकी है।"))
        }
        val cleanKey = rawKey.trim().replace(Regex("\\s+"), "")
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val trialStart = prefs.getLong(KEY_TRIAL_START, 0L)
        val trialUsed = prefs.getBoolean(KEY_TRIAL_USED, false)
        saveVault(context, cleanKey, trialStart, now, trialUsed, remoteRevoked = false)
        refreshStatus(context)
        return Result.success("बधाई हो! License सक्रिय हो गया (${parsed.plan})।")
    }

    /**
     * Workflow A: Fetches `licenses/<sha256(AURA-PUB-v1:DEVICE_CODE)>.json` directly from GitHub
     * (no token or API rate limit). Still verifies the ECDSA P-256 signature & Device-ID binding
     * locally so spoofed files cannot unlock the app.
     */
    suspend fun syncLicenseFromGitHub(
        context: Context,
        silent: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!silent) _state.value = _state.value.copy(isSyncing = true)
        runCatching {
            val hash = getPublicLicenseHash(context)
            val url = "$GITHUB_LICENSES_BASE_URL/$hash.json?t=${System.currentTimeMillis()}"
            val req = Request.Builder()
                .url(url)
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "AURA-AI-Android")
                .get()
                .build()

            val (code, body) = httpClient.newCall(req).execute().use { resp ->
                resp.code to resp.body?.string().orEmpty()
            }

            if (code == 404) {
                val msg = "इस Device Code के लिए अभी कोई ऑनलाइन लाइसेंस जारी नहीं हुआ है।"
                if (!silent) return@withContext Result.failure(IllegalStateException(msg))
                return@runCatching msg
            }
            if (code !in 200..299) {
                throw IllegalStateException("GitHub लाइसेंस सिंक त्रुटि (HTTP $code)")
            }

            val obj = JSONObject(body)
            val status = obj.optString("status").trim().uppercase(Locale.US)
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val trialStart = prefs.getLong(KEY_TRIAL_START, 0L)

            when (status) {
                "REVOKED" -> {
                    saveVault(context, "", trialStart, now, true, remoteRevoked = true)
                    withContext(Dispatchers.Main) { refreshStatus(context) }
                    "यह लाइसेंस एडमिन द्वारा निरस्त (Revoked) कर दिया गया है।"
                }
                "ACTIVE" -> {
                    val key = obj.optString("key").trim()
                    if (key.isBlank()) throw IllegalStateException("ऑनलाइन लाइसेंस रिकॉर्ड में Key खाली है।")
                    val res = activateKey(context, key).getOrThrow()
                    "GitHub Auto-Sync सफल! $res"
                }
                else -> "अज्ञात लाइसेंस स्थिति: $status"
            }
        }.also {
            _state.value = _state.value.copy(isSyncing = false)
        }
    }
}
