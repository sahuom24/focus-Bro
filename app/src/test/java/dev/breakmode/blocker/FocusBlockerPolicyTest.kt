package dev.breakmode.blocker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusBlockerPolicyTest {

    private val ownPkg = "com.focusbro.myapp"
    private val chessPkg = "com.chess"
    private val whatsappPkg = "com.whatsapp"

    private fun evaluate(
        pkg: String,
        cls: String = "",
        allowed: Set<String> = setOf(chessPkg, whatsappPkg),
        inAllowedFlow: Boolean = false,
        dialerOrSms: Boolean = false,
        upiOrBanking: Boolean = false,
        ime: Boolean = false,
        camera: Boolean = false,
        home: Boolean = false,
        launchable: Boolean = true,
    ): WindowDecision = FocusBlockerPolicy.decide(
        packageName = pkg,
        className = cls,
        ownPackageName = ownPkg,
        allowedPackages = allowed,
        inAllowedAppFlow = inAllowedFlow,
        isDialerOrSms = { dialerOrSms },
        isUpiOrBanking = { upiOrBanking },
        isInputMethod = { ime },
        isSystemCamera = { camera },
        isHomeLauncher = { home },
        isLaunchableFrontendApp = { launchable },
    )

    @Test
    fun chessWithOemGameBoosterAndPlayGamesStaysAllowed() {
        val chessOpen = evaluate(pkg = chessPkg)
        assertEquals(WindowAction.ALLOW, chessOpen.action)
        assertTrue(chessOpen.nextInAllowedAppFlow)

        // Samsung, Oppo/OnePlus, Xiaomi, Vivo, and generic Game Boosters never block Chess
        for (booster in listOf(
            "com.samsung.android.game.gametools",
            "com.samsung.android.game.gos",
            "com.oplus.games",
            "com.coloros.gamespace",
            "com.xiaomi.joyose",
            "com.vivo.gamecube",
            "com.vendor.custom.gamebooster",
        )) {
            val res = evaluate(pkg = booster, inAllowedFlow = true, launchable = true)
            assertEquals("Expected $booster to be allowed", WindowAction.ALLOW, res.action)
            assertTrue(res.nextInAllowedAppFlow)
        }

        // Play Games sign-in overlay triggered from Chess stays allowed while in Chess flow
        val playGamesInChess = evaluate(pkg = "com.google.android.play.games", inAllowedFlow = true)
        assertEquals(WindowAction.ALLOW, playGamesInChess.action)
        assertTrue(playGamesInChess.nextInAllowedAppFlow)
    }

    @Test
    fun keyboardsAlwaysAllowedEvenWhenNotPickedInEssentials() {
        for (imePkg in listOf(
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.touchtype.swiftkey",
        )) {
            val res = evaluate(pkg = imePkg, inAllowedFlow = true, launchable = true)
            assertEquals("Expected keyboard $imePkg to be allowed", WindowAction.ALLOW, res.action)
            assertTrue(res.nextInAllowedAppFlow)
        }

        // Even a third-party keyboard detected dynamically via InputMethodManager stays allowed
        val customIme = evaluate(pkg = "org.example.keyboard", ime = true, launchable = true)
        assertEquals(WindowAction.ALLOW, customIme.action)
    }

    @Test
    fun cameraAllowedWhenInvokedFromAllowedOrUpiAppButBlockedStandalone() {
        val fromWhatsapp = evaluate(pkg = "com.android.camera", inAllowedFlow = true, camera = true)
        assertEquals(WindowAction.ALLOW, fromWhatsapp.action)
        assertTrue(fromWhatsapp.nextInAllowedAppFlow)

        // Returning to FocusBro ends the allowed flow
        val backHome = evaluate(pkg = ownPkg, inAllowedFlow = true)
        assertEquals(WindowAction.ALLOW, backHome.action)
        assertFalse(backHome.nextInAllowedAppFlow)

        // Opening Camera standalone when not added to essentials stays blocked
        val standaloneCamera = evaluate(pkg = "com.android.camera", inAllowedFlow = false, camera = true)
        assertEquals(WindowAction.BLOCK, standaloneCamera.action)
        assertFalse(standaloneCamera.nextInAllowedAppFlow)
    }

    @Test
    fun deepSystemAndNonLauncherComponentsNeverBlock() {
        for (helperPkg in listOf(
            "com.google.android.providers.media.module",
            "com.android.intentresolver",
            "com.lbe.security.miui",
            "com.unknown.vendor.overlay",
        )) {
            val res = evaluate(pkg = helperPkg, inAllowedFlow = true, launchable = false)
            assertEquals("Non-launcher helper $helperPkg must not block", WindowAction.ALLOW, res.action)
            assertTrue(res.nextInAllowedAppFlow)
        }
    }

    @Test
    fun disallowedFrontendAppsHomeAndSettingsRulesHold() {
        val instagram = evaluate(pkg = "com.instagram.android", inAllowedFlow = true, launchable = true)
        assertEquals(WindowAction.BLOCK, instagram.action)
        assertFalse(instagram.nextInAllowedAppFlow)

        val home = evaluate(pkg = "com.sec.android.app.launcher", inAllowedFlow = true, home = true)
        assertEquals(WindowAction.RETURN_TO_FOCUS_HOME, home.action)
        assertFalse(home.nextInAllowedAppFlow)

        val settings = evaluate(pkg = "com.android.settings", inAllowedFlow = true, launchable = true)
        assertEquals(WindowAction.ALLOW, settings.action)

        val upi = evaluate(pkg = "com.phonepe.app", upiOrBanking = true, launchable = true)
        assertEquals(WindowAction.ALLOW, upi.action)
        assertTrue(upi.nextInAllowedAppFlow)

        // Standalone launchable app with a game-helper token must stay blocked outside an allowed flow
        val standaloneBooster = evaluate(
            pkg = "com.vendor.custom.gamebooster",
            inAllowedFlow = false,
            launchable = true,
        )
        assertEquals(WindowAction.BLOCK, standaloneBooster.action)
        assertFalse(standaloneBooster.nextInAllowedAppFlow)
    }
}
