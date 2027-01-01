package com.voiceagent.os.core.license

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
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
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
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

enum class PaymentDoorStatus {
    IDLE,            // Ready to request a new payment link (opens 120s door)
    OPEN,            // 120-second window active (auto-checking GitHub)
    EXPIRED          // 120s window closed — must request a fresh payment link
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
    val isUnlocked: Boolean = false,
    val paymentDoorStatus: PaymentDoorStatus = PaymentDoorStatus.IDLE,
    val paymentDoorSessionId: String = "",
    val paymentDoorPlan: String = "PRO-30D",
    val paymentDoorEncryptedCode: String = "",
    val paymentDoorRemainingSec: Int = 0,
    val paymentDoorExpiresEpochSec: Long = 0L
)

/**
 * Offline Asymmetric ECDSA P-256 License Engine + GitHub Workflow A Auto-Fetch & Revoke
 * + 120-Second Sealed Payment Door (ECIES P-256 + AES-256-GCM Encrypted Code)
 * + Multi-Layer Anti-Tamper Firewall.
 */
object AuraLicenseManager {

    // Encrypted Payment Relay URL (keeps owner phone/bank/UPI/email completely out of APK & URLs)
    // Example later: "https://pay.yourdomain.workers.dev/pay"
    const val PAYMENT_RELAY_URL = ""

    // Optional contact fallback URL (kept blank per owner request)
    const val LICENSE_CONTACT_URL = ""

    const val PAYMENT_DOOR_DURATION_SEC = 120
    const val PAYMENT_DOOR_DURATION_MS = PAYMENT_DOOR_DURATION_SEC * 1000L
    const val PAYMENT_DOOR_POLL_INTERVAL_SEC = 10

    private const val GITHUB_LICENSES_BASE_URL =
        "https://raw.githubusercontent.com/Atul2041/VoiceAgentOS/main/licenses"

    private const val PREFS = "aura_license_vault"
    private const val KEY_LICENSE = "lic_token"
    private const val KEY_TRIAL_START = "tr_start"
    private const val KEY_MAX_SEEN = "clk_max"
    private const val KEY_SEAL = "vault_hmac"
    private const val KEY_TRIAL_USED = "tr_used"
    private const val KEY_REVOKED = "remote_revoked"

    // Separate HMAC-sealed keys for the 120s payment door (preserves v3.3.0 KEY_SEAL compatibility)
    private const val KEY_DOOR_ID = "pay_door_id"
    private const val KEY_DOOR_PLAN = "pay_door_plan"
    private const val KEY_DOOR_CODE = "pay_door_code"
    private const val KEY_DOOR_WALL = "pay_door_wall"
    private const val KEY_DOOR_ELAPSED = "pay_door_elapsed"
    private const val KEY_DOOR_BOOT = "pay_door_boot"
    private const val KEY_DOOR_EXPIRED = "pay_door_expired"
    private const val KEY_DOOR_SEAL = "pay_door_hmac"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val TRIAL_DURATION_MS = 24L * 60L * 60L * 1000L
    private const val CLOCK_TOLERANCE_MS = 5L * 60L * 1000L
    private const val MS_PER_DAY = 24L * 60L * 60L * 1000L

    // Official ECDSA P-256 SPKI Public Key for License Verification (Private Key strictly offline)
    private const val PUBLIC_KEY_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEDk9zUBPDe/cHtf6CTSLn+wE9tCD0Eh3S6+pVbW0DGddc2YbYjzmU7h4330YqsplyqzrQ30BRFXZLp17GrXX/ow=="

    // Dedicated EC P-256 SPKI Public Key for ECIES Payment Code Encryption (Private Key strictly offline)
    private const val PAYMENT_ENC_PUBLIC_KEY_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE8I3MicqOzvloW7VKTyhSrLPKHrvsr+zid60Nn6BJf2Cb8x0nLSpnE7+T76sehvX2zmOfRblrxHQ+7dODbjlJ+Q=="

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

    private fun getBootCount(context: Context): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    private fun b64UrlNoPad(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    /**
     * Encrypts `{v, d, h, s, iat, exp}` with ECIES P-256 (ephemeral ECDH + SHA-256 KDF + AES-256-GCM)
     * against `PAYMENT_ENC_PUBLIC_KEY_B64`. Zero owner details (phone/bank/UPI/email) live in the APK
     * or payment code, and only the owner's offline/server private key can decrypt it.
     */
    private fun createEncryptedPaymentCode(
        context: Context,
        sessionId: String,
        planCode: String,
        issuedEpochSec: Long,
        expiresEpochSec: Long
    ): String {
        val device = getDeviceCode(context)
        val payloadJson = JSONObject().apply {
            put("v", 1)
            put("d", device)
            put("s", sessionId)
            put("p", planCode)
            put("iat", issuedEpochSec)
            put("exp", expiresEpochSec)
        }.toString().toByteArray(Charsets.UTF_8)

        val ownerPubBytes = Base64.decode(PAYMENT_ENC_PUBLIC_KEY_B64, Base64.DEFAULT)
        val ownerPubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(ownerPubBytes))

        val kpg = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"), SecureRandom())
        }
        val ephPair = kpg.generateKeyPair()
        val agreement = KeyAgreement.getInstance("ECDH").apply {
            init(ephPair.private)
            doPhase(ownerPubKey, true)
        }
        val sharedSecret = agreement.generateSecret()
        val kdfInput = sharedSecret + "AURA-PAY-ENC-v1".toByteArray(Charsets.UTF_8)
        val aesKeyBytes = MessageDigest.getInstance("SHA-256").digest(kdfInput)

        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKeyBytes, "AES"), GCMParameterSpec(128, iv))
            updateAAD("APAY1".toByteArray(Charsets.UTF_8))
        }
        val cipherAndTag = cipher.doFinal(payloadJson)
        val ephPubDer = ephPair.public.encoded
        return "APAY1.${b64UrlNoPad(ephPubDer)}.${b64UrlNoPad(iv)}.${b64UrlNoPad(cipherAndTag)}"
    }

    private fun computeDoorHmac(
        context: Context,
        doorId: String,
        planCode: String,
        encryptedCode: String,
        wallStart: Long,
        elapsedStart: Long,
        bootCount: Int,
        expiredOnce: Boolean
    ): String {
        val device = getDeviceCode(context)
        val cert = getInstalledCertSha256(context).take(16)
        val secret = "AURA-DOOR-v2|$device|$cert".toByteArray(Charsets.UTF_8)
        val data = "$doorId|$planCode|$encryptedCode|$wallStart|$elapsedStart|$bootCount|$expiredOnce".toByteArray(Charsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(secret, "HmacSHA256"))
        }
        return mac.doFinal(data).joinToString("") { "%02x".format(it) }
    }

    private fun saveDoorState(
        context: Context,
        doorId: String,
        planCode: String,
        encryptedCode: String,
        wallStart: Long,
        elapsedStart: Long,
        bootCount: Int,
        expiredOnce: Boolean
    ) {
        val seal = computeDoorHmac(context, doorId, planCode, encryptedCode, wallStart, elapsedStart, bootCount, expiredOnce)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_DOOR_ID, doorId)
            .putString(KEY_DOOR_PLAN, planCode)
            .putString(KEY_DOOR_CODE, encryptedCode)
            .putLong(KEY_DOOR_WALL, wallStart)
            .putLong(KEY_DOOR_ELAPSED, elapsedStart)
            .putInt(KEY_DOOR_BOOT, bootCount)
            .putBoolean(KEY_DOOR_EXPIRED, expiredOnce)
            .putString(KEY_DOOR_SEAL, seal)
            .apply()
    }

    data class PaymentDoorSnapshot(
        val status: PaymentDoorStatus = PaymentDoorStatus.IDLE,
        val sessionId: String = "",
        val planCode: String = "PRO-30D",
        val encryptedCode: String = "",
        val remainingSec: Int = 0,
        val expiresEpochSec: Long = 0L
    )

    /**
     * Evaluates the sealed 120-second payment door using both wall-clock time and monotonic
     * elapsedRealtime (plus boot count & HMAC check) so minimizing, force-closing, or rolling
     * the device clock backward cannot extend an open payment window.
     */
    fun getPaymentDoorSnapshot(context: Context): PaymentDoorSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val doorId = prefs.getString(KEY_DOOR_ID, "").orEmpty()
        val planCode = prefs.getString(KEY_DOOR_PLAN, "PRO-30D").orEmpty().ifBlank { "PRO-30D" }
        val encryptedCode = prefs.getString(KEY_DOOR_CODE, "").orEmpty()
        val wallStart = prefs.getLong(KEY_DOOR_WALL, 0L)
        val elapsedStart = prefs.getLong(KEY_DOOR_ELAPSED, 0L)
        val bootCount = prefs.getInt(KEY_DOOR_BOOT, -1)
        val expiredOnce = prefs.getBoolean(KEY_DOOR_EXPIRED, false)
        val seal = prefs.getString(KEY_DOOR_SEAL, "").orEmpty()

        val hasData = doorId.isNotBlank() || encryptedCode.isNotBlank() || wallStart > 0L || expiredOnce || seal.isNotBlank()
        if (!hasData) return PaymentDoorSnapshot(PaymentDoorStatus.IDLE)

        val expectedSeal = computeDoorHmac(context, doorId, planCode, encryptedCode, wallStart, elapsedStart, bootCount, expiredOnce)
        if (seal != expectedSeal) {
            saveDoorState(context, "", "PRO-30D", "", 0L, 0L, -1, expiredOnce = true)
            return PaymentDoorSnapshot(PaymentDoorStatus.EXPIRED)
        }

        if (doorId.isBlank() || encryptedCode.isBlank()) {
            return PaymentDoorSnapshot(
                status = if (expiredOnce) PaymentDoorStatus.EXPIRED else PaymentDoorStatus.IDLE,
                planCode = planCode
            )
        }

        val nowWall = System.currentTimeMillis()
        val wallElapsed = nowWall - wallStart
        if (wallElapsed < -1000L) {
            // Clock rollback detected during active payment door — close immediately
            saveDoorState(context, "", planCode, "", 0L, 0L, -1, expiredOnce = true)
            return PaymentDoorSnapshot(PaymentDoorStatus.EXPIRED, planCode = planCode)
        }

        val currentBoot = getBootCount(context)
        val nowElapsed = SystemClock.elapsedRealtime()
        val effectiveElapsed = if (bootCount >= 0 && currentBoot == bootCount && nowElapsed >= elapsedStart) {
            maxOf(wallElapsed, nowElapsed - elapsedStart)
        } else {
            wallElapsed
        }

        if (effectiveElapsed >= PAYMENT_DOOR_DURATION_MS) {
            saveDoorState(context, "", planCode, "", 0L, 0L, -1, expiredOnce = true)
            return PaymentDoorSnapshot(PaymentDoorStatus.EXPIRED, planCode = planCode)
        }

        val remainingMs = PAYMENT_DOOR_DURATION_MS - effectiveElapsed
        val remainingSec = ((remainingMs + 999L) / 1000L).toInt().coerceIn(1, PAYMENT_DOOR_DURATION_SEC)
        val expiresEpochSec = (wallStart + PAYMENT_DOOR_DURATION_MS) / 1000L
        return PaymentDoorSnapshot(
            status = PaymentDoorStatus.OPEN,
            sessionId = doorId,
            planCode = planCode,
            encryptedCode = encryptedCode,
            remainingSec = remainingSec,
            expiresEpochSec = expiresEpochSec
        )
    }

    private fun clearPaymentDoor(context: Context) {
        saveDoorState(context, "", "PRO-30D", "", 0L, 0L, -1, expiredOnce = false)
    }

    private fun LicenseUiState.withDoor(context: Context): LicenseUiState {
        val snap = getPaymentDoorSnapshot(context)
        return copy(
            paymentDoorStatus = snap.status,
            paymentDoorSessionId = snap.sessionId,
            paymentDoorPlan = snap.planCode,
            paymentDoorEncryptedCode = snap.encryptedCode,
            paymentDoorRemainingSec = snap.remainingSec,
            paymentDoorExpiresEpochSec = snap.expiresEpochSec
        )
    }

    /** Generates a brand-new ECIES-encrypted payment code & opens a 120-second door (only when IDLE or EXPIRED). */
    fun openPaymentDoor(context: Context, planCode: String = "PRO-30D"): PaymentDoorSnapshot {
        val existing = getPaymentDoorSnapshot(context)
        if (existing.status == PaymentDoorStatus.OPEN) {
            _state.value = _state.value.withDoor(context)
            return existing
        }
        val cleanPlan = when (planCode.uppercase(Locale.US)) {
            "PRO-1Y", "1Y" -> "PRO-1Y"
            "LIFETIME", "LIFE" -> "LIFETIME"
            else -> "PRO-30D"
        }
        val bytes = ByteArray(4)
        SecureRandom().nextBytes(bytes)
        val sessionId = bytes.joinToString("") { "%02X".format(it) }
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val bootCount = getBootCount(context)
        val issuedEpochSec = nowWall / 1000L
        val expiresEpochSec = (nowWall + PAYMENT_DOOR_DURATION_MS) / 1000L
        val encryptedCode = createEncryptedPaymentCode(context, sessionId, cleanPlan, issuedEpochSec, expiresEpochSec)

        saveDoorState(context, sessionId, cleanPlan, encryptedCode, nowWall, nowElapsed, bootCount, expiredOnce = false)
        val snap = getPaymentDoorSnapshot(context)
        _state.value = _state.value.copy(
            paymentDoorStatus = snap.status,
            paymentDoorSessionId = snap.sessionId,
            paymentDoorPlan = snap.planCode,
            paymentDoorEncryptedCode = snap.encryptedCode,
            paymentDoorRemainingSec = snap.remainingSec,
            paymentDoorExpiresEpochSec = snap.expiresEpochSec
        )
        return snap
    }

    /** Cheap 1-second UI tick updater for the 120-second countdown without redoing ECDSA checks. */
    fun refreshPaymentDoorTick(context: Context): PaymentDoorSnapshot {
        val snap = getPaymentDoorSnapshot(context)
        _state.value = _state.value.copy(
            paymentDoorStatus = snap.status,
            paymentDoorSessionId = snap.sessionId,
            paymentDoorPlan = snap.planCode,
            paymentDoorEncryptedCode = snap.encryptedCode,
            paymentDoorRemainingSec = snap.remainingSec,
            paymentDoorExpiresEpochSec = snap.expiresEpochSec
        )
        return snap
    }

    /**
     * Builds the opaque payment URL containing ONLY the ECIES-encrypted `?code=APAY1...` token
     * (no plain Device Code and no owner bank/UPI/phone details inside the APK or query string).
     */
    fun buildPaymentDoorUrl(snap: PaymentDoorSnapshot): String {
        if (snap.status != PaymentDoorStatus.OPEN || snap.encryptedCode.isBlank()) return ""
        val relay = PAYMENT_RELAY_URL.trim()
        val contact = LICENSE_CONTACT_URL.trim()
        val encCode = URLEncoder.encode(snap.encryptedCode, "UTF-8")
        return when {
            relay.isNotBlank() -> {
                val sep = if (relay.contains("?")) "&" else "?"
                "${relay}${sep}code=$encCode"
            }
            contact.isNotBlank() -> {
                if (contact.contains("wa.me", ignoreCase = true) || contact.contains("api.whatsapp.com", ignoreCase = true)) {
                    val msg = "AURA Payment Code (Valid ${PAYMENT_DOOR_DURATION_SEC}s)\nRef: ${snap.sessionId}\n${snap.encryptedCode}"
                    val sep = if (contact.contains("?")) "&" else "?"
                    "${contact}${sep}text=${URLEncoder.encode(msg, "UTF-8")}"
                } else {
                    val sep = if (contact.contains("?")) "&" else "?"
                    "${contact}${sep}code=$encCode"
                }
            }
            else -> ""
        }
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

    /** Evaluates all firewall layers and updates live `state` (with live 120s payment door). */
    fun refreshStatus(context: Context): LicenseUiState {
        val next = evaluateCoreStatus(context).withDoor(context)
        _state.value = next
        return next
    }

    private fun evaluateCoreStatus(context: Context): LicenseUiState {
        val deviceCode = getDeviceCode(context)
        val certOk = isCertAuthentic(context)
        if (!certOk) {
            return LicenseUiState(
                status = LicenseStatus.TAMPERED,
                deviceCode = deviceCode,
                certVerified = false,
                clockVerified = true,
                isUnlocked = false,
                message = "Firewall Alert: इस APK का सिग्नेचर बदला गया है। कृपया केवल आधिकारिक AURA AI इंस्टॉल करें।"
            )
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
            return LicenseUiState(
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
                    return LicenseUiState(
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
                } else {
                    if (!clockOk) {
                        return LicenseUiState(
                            status = LicenseStatus.TAMPERED,
                            deviceCode = deviceCode,
                            planLabel = parsed.plan,
                            trialAlreadyUsed = trialUsed,
                            certVerified = true,
                            clockVerified = false,
                            isUnlocked = false,
                            message = "Firewall Alert: फोन की तारीख/समय पीछे किया गया है। सही समय सेट करें।"
                        )
                    }
                    val todayEpochDay = now / MS_PER_DAY
                    if (todayEpochDay <= parsed.expiryEpochDay) {
                        val expDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                            .format(Date(parsed.expiryEpochDay * MS_PER_DAY))
                        saveVault(context, storedKey, trialStart, nextMaxSeen, trialUsed)
                        return LicenseUiState(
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
                    } else {
                        saveVault(context, storedKey, trialStart, nextMaxSeen, trialUsed)
                        return LicenseUiState(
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
                    }
                }
            }
        }

        // 2. Check HMAC vault integrity & clock tampering for trial
        if (!sealOk) {
            return LicenseUiState(
                status = LicenseStatus.TAMPERED,
                deviceCode = deviceCode,
                trialAlreadyUsed = true,
                certVerified = true,
                clockVerified = clockOk,
                isUnlocked = false,
                message = "Firewall Alert: लोकल लाइसेंस डेटा के साथ छेड़छाड़ मिली। कृपया असली License Key डालें।"
            )
        }

        if (trialStart > 0L) {
            if (!clockOk) {
                return LicenseUiState(
                    status = LicenseStatus.TAMPERED,
                    deviceCode = deviceCode,
                    trialAlreadyUsed = true,
                    certVerified = true,
                    clockVerified = false,
                    isUnlocked = false,
                    message = "Firewall Alert: ट्रायल बढ़ाने के लिए समय पीछे किया गया है। सही समय सेट करें या Key डालें।"
                )
            }
            val elapsed = now - trialStart
            if (elapsed in 0 until TRIAL_DURATION_MS) {
                val remMs = TRIAL_DURATION_MS - elapsed
                val hrs = remMs / (60L * 60L * 1000L)
                val mins = (remMs % (60L * 60L * 1000L)) / (60L * 1000L)
                saveVault(context, storedKey, trialStart, nextMaxSeen, true)
                return LicenseUiState(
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
            } else {
                saveVault(context, storedKey, trialStart, nextMaxSeen, true)
                return LicenseUiState(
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
            }
        }

        // 3. Fresh install — locked until user activates Key or starts 24h Free Trial
        return LicenseUiState(
            status = LicenseStatus.LOCKED,
            deviceCode = deviceCode,
            planLabel = "Not Activated",
            trialAlreadyUsed = trialUsed,
            certVerified = true,
            clockVerified = true,
            isUnlocked = false,
            message = "AURA AI शुरू करने के लिए License Key डालें या 24 घंटे का मुफ़्त ट्रायल चालू करें।"
        )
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
        clearPaymentDoor(context)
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
