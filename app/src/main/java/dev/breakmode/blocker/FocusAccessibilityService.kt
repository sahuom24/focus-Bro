package dev.breakmode.blocker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.telecom.TelecomManager
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import dev.breakmode.apps.DefaultCommunicationApps
import dev.breakmode.session.ActiveBreak
import dev.breakmode.session.BreakRepository
import dev.breakmode.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

internal enum class WindowAction {
    ALLOW,
    RETURN_TO_FOCUS_HOME,
    BLOCK,
}

internal data class WindowDecision(
    val action: WindowAction,
    val nextInAllowedAppFlow: Boolean,
)

/**
 * Pure policy engine for window-state enforcement so all allow/block rules are deterministic
 * and directly unit-testable on the JVM.
 */
internal object FocusBlockerPolicy {

    fun decide(
        packageName: String,
        className: String,
        ownPackageName: String,
        allowedPackages: Set<String>,
        inAllowedAppFlow: Boolean,
        isDialerOrSms: () -> Boolean,
        isUpiOrBanking: () -> Boolean,
        isInputMethod: () -> Boolean,
        isSystemCamera: () -> Boolean,
        isHomeLauncher: () -> Boolean,
        isLaunchableFrontendApp: () -> Boolean,
    ): WindowDecision {
        // FocusBro itself always ends any transient allowed-app flow (e.g., camera capture).
        if (packageName == ownPackageName) {
            return WindowDecision(WindowAction.ALLOW, nextInAllowedAppFlow = false)
        }

        // User-selected essential apps, dialer, SMS, and UPI/banking apps are explicitly allowed.
        if (packageName in allowedPackages || isDialerOrSms() || isUpiOrBanking()) {
            return WindowDecision(WindowAction.ALLOW, nextInAllowedAppFlow = true)
        }

        // Keep Android System Settings and Package Installers accessible per Play Policy.
        if (isSettingsOrInstaller(packageName)) {
            return WindowDecision(WindowAction.ALLOW, nextInAllowedAppFlow = false)
        }

        // Core Android system UI, dialogs, pickers, biometrics, and auth prompts never trigger a block.
        if (packageName in FocusAccessibilityService.SYSTEM_PACKAGES ||
            isBiometricOrSecurity(packageName, className)
        ) {
            return WindowDecision(WindowAction.ALLOW, nextInAllowedAppFlow = inAllowedAppFlow)
        }

        // Keyboards (Gboard, Samsung Keyboard, SwiftKey, etc.) must always work inside allowed apps.
        if (packageName in FocusAccessibilityService.KNOWN_IME_PACKAGES || isInputMethod()) {
            return WindowDecision(WindowAction.ALLOW, nextInAllowedAppFlow = inAllowedAppFlow)
        }

        // OEM Game Boosters / Game Mode overlays launch automatically alongside allowed games (e.g., Chess).
        if (inAllowedAppFlow && isGameBoosterOrHelper(packageName, className)) {
            return WindowDecision(WindowAction.ALLOW, nextInAllowedAppFlow = inAllowedAppFlow)
        }

        // Helper flows launched directly from an allowed app (system Camera capture, Play Games sign-in overlay).
        if (inAllowedAppFlow && (packageName in ALLOWED_APP_HELPER_PACKAGES || isSystemCamera())) {
            return WindowDecision(WindowAction.ALLOW, nextInAllowedAppFlow = true)
        }

        // Do not allow exiting to the home screen while a focus session is active.
        if (isHomeLauncher()) {
            return WindowDecision(WindowAction.RETURN_TO_FOCUS_HOME, nextInAllowedAppFlow = false)
        }

        // Only block user-launchable frontend apps (MAIN/LAUNCHER). Deep OS/background services
        // and overlays have no launcher entry (and cannot be picked in FocusBro) and stay untouched.
        if (!isLaunchableFrontendApp()) {
            return WindowDecision(WindowAction.ALLOW, nextInAllowedAppFlow = inAllowedAppFlow)
        }

        return WindowDecision(WindowAction.BLOCK, nextInAllowedAppFlow = false)
    }

    fun isSettingsOrInstaller(packageName: String): Boolean {
        return packageName == "com.android.settings" ||
            packageName.endsWith(".settings") ||
            packageName.startsWith("com.android.settings.") ||
            packageName.startsWith("com.samsung.android.settings") ||
            packageName in FocusAccessibilityService.PACKAGE_INSTALLER_PACKAGES
    }

    fun isBiometricOrSecurity(packageName: String, className: String): Boolean {
        val lowerPkg = packageName.lowercase()
        val lowerClass = className.lowercase()

        if (lowerPkg.contains("fingerprint") ||
            lowerPkg.contains("biometric") ||
            lowerPkg.contains("authframework") ||
            lowerPkg.contains("authservice") ||
            lowerPkg.contains("securityadd") ||
            lowerPkg.contains("guardprovider") ||
            lowerPkg.contains("keyguard") ||
            lowerPkg.contains("permissioncontroller") ||
            lowerPkg.contains("intentresolver")
        ) {
            return true
        }

        return lowerClass.contains("fingerprint") ||
            lowerClass.contains("biometric") ||
            lowerClass.contains("faceunlock") ||
            lowerClass.contains("credential") ||
            lowerClass.contains("confirmlock") ||
            lowerClass.contains("keyguard") ||
            lowerClass.contains("devicecredential") ||
            lowerClass.contains("resolveractivity") ||
            lowerClass.contains("chooseractivity")
    }

    fun isGameBoosterOrHelper(packageName: String, className: String): Boolean {
        if (packageName in FocusAccessibilityService.GAME_BOOSTER_PACKAGES) return true
        val lowerPkg = packageName.lowercase()
        val lowerClass = className.lowercase()
        return GAME_HELPER_TOKENS.any { token ->
            lowerPkg.contains(token) || lowerClass.contains(token)
        }
    }

    private val GAME_HELPER_TOKENS = listOf(
        "gamebooster",
        "gametools",
        "gamespace",
        "gamecube",
        "gamemode",
        "gameturbo",
        "gameoverlay",
        "gamewidget",
        "gameassistant",
    )

    private val ALLOWED_APP_HELPER_PACKAGES = setOf(
        "com.google.android.play.games",
    )
}

/**
 * Enforces focus mode by restricting disallowed user-facing frontend apps while ensuring essential
 * Android system controls, keyboards, OEM game helpers, notifications, calls, and settings
 * remain fully accessible.
 */
class FocusAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastToastTime = 0L
    private var lastBreakStartedAtMillis = -1L
    private var inAllowedAppFlow = false
    private var hadActiveSession = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        val repository = BreakRepository.get(applicationContext)
        updateServiceScope(repository.active.value)
        serviceScope.launch {
            repository.active.collect { active ->
                if (active != null) {
                    hadActiveSession = true
                } else if (hadActiveSession) {
                    hadActiveSession = false
                    inAllowedAppFlow = false
                    if (repository.settings.value.autoDisableAccessibility) {
                        updateServiceScope(null)
                        runCatching { disableSelf() }
                        return@collect
                    }
                }
                updateServiceScope(active)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun updateServiceScope(active: ActiveBreak?) {
        val info = serviceInfo ?: return
        if (active == null || active.isOver() || active.isBreakPhase) {
            // Completely mute all accessibility event delivery outside focus sessions and during breaks.
            info.eventTypes = 0
            info.packageNames = emptyArray()
        } else {
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            info.flags = AccessibilityServiceInfo.DEFAULT
            info.notificationTimeout = 50
            info.packageNames = computeMonitoredPackages(active)
        }
        runCatching { serviceInfo = info }
    }

    private fun computeMonitoredPackages(active: ActiveBreak): Array<String>? {
        return runCatching {
            val ownPkg = applicationContext.packageName
            val phonePkg = DefaultCommunicationApps.getPhonePackage(applicationContext)
            val smsPkg = DefaultCommunicationApps.getMessagesPackage(applicationContext)
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val upiIntent = Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay"))

            val upiHandlers = packageManager.queryIntentActivities(upiIntent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()

            val launchables = packageManager.queryIntentActivities(launcherIntent, 0)
                .mapNotNull { it.activityInfo?.packageName }
            val homes = packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_ALL)
                .mapNotNull { it.activityInfo?.packageName }

            val candidates = (launchables + homes + listOf(ownPkg))
                .distinct()
                .filter { pkg ->
                    pkg != phonePkg &&
                        pkg != smsPkg &&
                        !isDefaultMessagesApp(pkg) &&
                        pkg !in UPI_AND_BANKING_PACKAGES &&
                        pkg !in upiHandlers &&
                        !FocusBlockerPolicy.isSettingsOrInstaller(pkg) &&
                        pkg !in SYSTEM_PACKAGES
                }
            if (candidates.isEmpty()) null else candidates.toTypedArray()
        }.getOrNull()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        if (BreakRepository.get(applicationContext).active.value == null) return
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString().orEmpty()

        checkAndEnforce(packageName, className)
    }

    private fun checkAndEnforce(packageName: String, className: String) {
        val repository = BreakRepository.get(applicationContext)
        val active = repository.active.value ?: return
        if (active.isBreakPhase) return

        if (active.isOver()) {
            inAllowedAppFlow = false
            repository.syncWithClock(allowAutoStartSchedule = false)
            return
        }

        if (lastBreakStartedAtMillis != active.startedAtMillis) {
            lastBreakStartedAtMillis = active.startedAtMillis
            inAllowedAppFlow = false
        }

        val decision = FocusBlockerPolicy.decide(
            packageName = packageName,
            className = className,
            ownPackageName = applicationContext.packageName,
            allowedPackages = active.allowedPackages,
            inAllowedAppFlow = inAllowedAppFlow,
            isDialerOrSms = { isDialerOrInCall(packageName) || isDefaultMessagesApp(packageName) },
            isUpiOrBanking = { isUpiOrBankingApp(packageName, inAllowedAppFlow) },
            isInputMethod = { isInputMethod(packageName) },
            isSystemCamera = { isCameraPackage(packageName) },
            isHomeLauncher = { isLauncherPackage(packageName) },
            isLaunchableFrontendApp = { isLaunchableFrontendApp(packageName) },
        )

        inAllowedAppFlow = decision.nextInAllowedAppFlow

        when (decision.action) {
            WindowAction.ALLOW -> return
            WindowAction.RETURN_TO_FOCUS_HOME -> bringFocusScreenToFront()
            WindowAction.BLOCK -> blockApp(packageName)
        }
    }

    private fun bringFocusScreenToFront(blockedPackageName: String? = null) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            if (blockedPackageName != null) {
                putExtra(EXTRA_BLOCKED_PACKAGE, blockedPackageName)
            }
        }
        runCatching { startActivity(intent) }
    }

    private fun blockApp(packageName: String) {
        bringFocusScreenToFront(blockedPackageName = packageName)

        val now = System.currentTimeMillis()
        if (now - lastToastTime > TOAST_INTERVAL_MS) {
            lastToastTime = now
            val label = getAppLabel(packageName)
            mainHandler.post {
                Toast.makeText(
                    applicationContext,
                    "$label is restricted during focus mode",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private fun isLaunchableFrontendApp(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(packageName)
            packageManager.queryIntentActivities(intent, 0).isNotEmpty()
        }.getOrDefault(false)
    }

    private fun isLauncherPackage(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolve = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            if (resolve?.activityInfo?.packageName == packageName) return true
            val list = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            list.any { it.activityInfo?.packageName == packageName }
        }.getOrDefault(false)
    }

    private fun isInputMethod(packageName: String): Boolean {
        return runCatching {
            val defaultIme = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD,
            )
            if (defaultIme != null &&
                ComponentName.unflattenFromString(defaultIme)?.packageName == packageName
            ) {
                return true
            }
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
            imm.enabledInputMethodList.any { it.packageName == packageName } ||
                imm.inputMethodList.any { it.packageName == packageName }
        }.getOrDefault(false)
    }

    private fun isCameraPackage(packageName: String): Boolean {
        if (packageName in KNOWN_CAMERA_PACKAGES) return true
        return runCatching {
            val photoIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).setPackage(packageName)
            if (packageManager.queryIntentActivities(photoIntent, 0).isNotEmpty()) return true
            val videoIntent = Intent(MediaStore.ACTION_VIDEO_CAPTURE).setPackage(packageName)
            packageManager.queryIntentActivities(videoIntent, 0).isNotEmpty()
        }.getOrDefault(false)
    }

    private fun isDialerOrInCall(packageName: String): Boolean {
        if (packageName == DefaultCommunicationApps.getPhonePackage(applicationContext)) return true
        return runCatching {
            val telecom = getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage == packageName
        }.getOrDefault(false)
    }

    private fun isDefaultMessagesApp(packageName: String): Boolean {
        val defaultSms = DefaultCommunicationApps.getMessagesPackage(applicationContext)
        if (!defaultSms.isNullOrBlank() && packageName == defaultSms) return true
        return packageName == "com.google.android.apps.messaging" ||
            packageName == "com.android.mms" ||
            packageName == "com.samsung.android.messaging"
    }

    private fun isUpiOrBankingApp(packageName: String, inAllowedAppFlow: Boolean): Boolean {
        if (packageName in UPI_AND_BANKING_PACKAGES) return true
        // Dynamic upi:// handlers (which can include messengers or shopping apps) are only
        // permitted when launched from inside an already-allowed app flow.
        if (!inAllowedAppFlow) return false
        return runCatching {
            val upiIntent = Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay")).setPackage(packageName)
            packageManager.queryIntentActivities(upiIntent, 0).isNotEmpty()
        }.getOrDefault(false)
    }

    private fun getAppLabel(packageName: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault("This app")
    }

    override fun onInterrupt() {
        // AccessibilityService required method
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "dev.breakmode.extra.BLOCKED_PACKAGE"
        private const val TOAST_INTERVAL_MS = 2000L

        val KNOWN_IME_PACKAGES = setOf(
            "com.google.android.inputmethod.latin", // Gboard
            "com.samsung.android.honeyboard",       // Samsung Keyboard
            "com.touchtype.swiftkey",               // Microsoft SwiftKey
            "com.miui.inputmethod",                 // Xiaomi IME
            "com.oplus.inputmethod",                // Oppo/OnePlus IME
            "com.android.inputmethod.latin",        // AOSP Keyboard
        )

        val KNOWN_CAMERA_PACKAGES = setOf(
            "com.android.camera",
            "com.android.camera2",
            "com.google.android.GoogleCamera",
            "com.sec.android.app.camera",
            "com.oplus.camera",
            "com.oppo.camera",
            "com.oneplus.camera",
            "com.miui.camera",
            "com.vivo.camera",
            "com.huawei.camera",
            "com.motorola.camera3",
            "com.nothing.camera",
            "com.sonyericsson.android.camera",
        )

        val GAME_BOOSTER_PACKAGES = setOf(
            "com.samsung.android.game.gametools",
            "com.samsung.android.game.gos",
            "com.samsung.android.game.gamehome",
            "com.oplus.games",
            "com.coloros.gamespace",
            "com.coloros.gamespaceui",
            "com.oneplus.gamespace",
            "com.heytap.games",
            "com.xiaomi.joyose",
            "com.xiaomi.gamecenter.sdk.service",
            "com.miui.gamecenter.sdk.service",
            "com.vivo.gamecube",
            "com.iqoo.gamecube",
            "com.vivo.gamewatch",
            "com.motorola.gamemode",
            "com.asus.gamewidget",
            "com.asus.armoury",
            "com.nothing.gamemode",
            "com.blackshark.gameassistant",
            "cn.nubia.gamemode",
        )

        val UPI_AND_BANKING_PACKAGES = setOf(
            "com.google.android.apps.nbu.paisa.user", // Google Pay
            "com.phonepe.app",                        // PhonePe
            "com.phonepe.simulator",
            "net.one97.paytm",                        // Paytm
            "in.org.npci.upiapp",                     // BHIM
            "com.dreamplug.androidapp",               // CRED
            "com.naviapp",                            // Navi
            "com.freecharge.android",                 // FreeCharge
            "com.mobikwik_new",                       // MobiKwik
            "com.sbi.lotusintouch",                   // YONO SBI
            "com.sbi.SBIFreedomPlus",                 // YONO Lite
            "com.csam.icici.bank.imobile",            // ICICI iMobile
            "com.snapwork.hdfc",                      // HDFC MobileBanking
            "com.hdfcbank.payzapp",                   // PayZapp
            "com.axis.mobile",                        // Axis Mobile
            "com.msf.kbank.mobile",                   // Kotak 811
            "com.bankofbaroda.mconnect",              // bob World
            "com.pnb.pnbone",                         // PNB ONE
            "com.canarabank.mobility",                // Canara ai1
            "com.infrasofttech.uboi",                 // Union Bank
            "com.indusind.mobilebanking",             // IndusMobile
            "com.fedmobile",                          // FedMobile
            "com.idfcfirstbank.optimus",              // IDFC FIRST
        )

        val PACKAGE_INSTALLER_PACKAGES = setOf(
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.miui.packageinstaller",
            "com.oplus.packageinstaller",
            "com.coloros.packageinstaller",
            "com.vivo.packageinstaller",
        )

        val SYSTEM_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.google.android.systemui",
            "com.samsung.android.app.cocktailbarservice",
            "com.miui.systemui",
            "com.huawei.systemui",
            "com.oppo.systemui",
            "com.oplus.systemui",
            "com.vivo.systemui",
            "com.oneplus.systemui",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.samsung.android.permissioncontroller",
            "com.lbe.security.miui",
            "com.oplus.securitypermission",
            "com.coloros.securitypermission",
            "com.vivo.permissionmanager",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.google.android.as",
            "com.google.android.tts",
            "com.google.android.webview",
            "com.android.webview",
            "com.android.htmlviewer",
            "com.android.keyguard",
            "com.samsung.android.biometrics.app.setting",
            "com.samsung.android.authframework",
            "com.samsung.android.authservice",
            "com.samsung.android.samsungpass",
            "com.samsung.android.samsungpassautofill",
            "com.sec.android.app.syscal",
            "com.coloros.fingerprint",
            "com.oplus.fingerprint",
            "com.coloros.safecenter",
            "com.oplus.safecenter",
            "com.miui.securityadd",
            "com.miui.guardprovider",
            "com.miui.securitycenter",
            "com.miui.securitycore",
            "com.miui.powerkeeper",
            "com.miui.notification",
            "com.vivo.fingerprint",
            "com.vivo.safecenter",
            "com.android.intentresolver",
            "com.google.android.intentresolver",
            "com.samsung.android.app.sharesheet",
            "com.android.documentsui",
            "com.google.android.documentsui",
            "com.android.providers.media",
            "com.android.providers.media.module",
            "com.google.android.providers.media.module",
            "com.android.providers.downloads",
            "com.android.providers.downloads.ui",
            "com.android.externalstorage",
            "com.android.printspooler",
            "com.android.captiveportallogin",
            "com.google.android.captiveportallogin",
            "com.android.nfc",
            "com.android.bluetooth",
            "com.android.cellbroadcastreceiver",
            "com.google.android.cellbroadcastreceiver",
            "com.android.emergency",
            "com.google.android.apps.safetyhub",
            "com.google.android.marvin.talkback",
            "com.samsung.android.accessibility.talkback",
            "com.android.phone",
            "com.android.server.telecom",
            "com.google.android.dialer",
            "com.samsung.android.incallui",
            "com.samsung.android.dialer",
        )

        fun isServiceEnabled(context: Context): Boolean {
            return runCatching {
                val expectedComponentName =
                    ComponentName(context, FocusAccessibilityService::class.java).flattenToString()
                val enabledServices = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                ) ?: return false
                val splitter = TextUtils.SimpleStringSplitter(':')
                splitter.setString(enabledServices)
                while (splitter.hasNext()) {
                    val service = splitter.next()
                    if (service.equals(expectedComponentName, ignoreCase = true)) {
                        return true
                    }
                }
                false
            }.getOrDefault(false)
        }
    }
}
