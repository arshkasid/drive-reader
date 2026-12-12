package app.drivereader.reader

import app.drivereader.core.CodeHandling
import app.drivereader.core.MaxLength
import app.drivereader.core.ReadMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NotificationDecisionTest {

    private val own = "app.drivereader"
    private lateinit var decider: ReaderDecider

    private val full = ReaderConfig(ReadMode.FULL, MaxLength.MEDIUM.chars, CodeHandling.SAY_SNIPPET, hideCodes = true)
    private val announce = full.copy(mode = ReadMode.ANNOUNCE)
    private val silent = full.copy(mode = ReadMode.SILENT)

    @Before
    fun setUp() {
        decider = ReaderDecider(own)
    }

    private fun n(
        key: String = "0|com.whatsapp|1|null|10001",
        pkg: String = "com.whatsapp",
        title: String? = "Anna",
        text: String? = "Running late, see you soon",
        ongoing: Boolean = false,
        summary: Boolean = false,
    ) = IncomingNotification(key, pkg, title, text, ongoing, summary)

    private fun decide(
        notification: IncomingNotification,
        config: ReaderConfig = full,
        now: Long = 1_000_000L,
        label: String? = "WhatsApp",
    ): Decision = decider.decide(notification, config, now) { label }

    private fun spoken(d: Decision): String {
        assertTrue("expected Speak but was $d", d is Decision.Speak)
        return (d as Decision.Speak).text
    }

    private fun skipped(d: Decision): SkipReason {
        assertTrue("expected Skip but was $d", d is Decision.Skip)
        return (d as Decision.Skip).reason
    }

    // Listening gate

    @Test
    fun gateRequiresDrivingModeOn() {
        assertFalse(NotificationFilter.isListening(false, 0L, 100L, false) { true })
        assertTrue(NotificationFilter.isListening(true, 0L, 100L, false) { false })
    }

    @Test
    fun gateRespectsPause() {
        assertFalse(NotificationFilter.isListening(true, 200L, 100L, false) { true })
        assertTrue(NotificationFilter.isListening(true, 100L, 100L, false) { true })
        assertTrue(NotificationFilter.isListening(true, 50L, 100L, false) { true })
    }

    @Test
    fun gateRespectsHeadphonesSetting() {
        assertFalse(NotificationFilter.isListening(true, 0L, 100L, true) { false })
        assertTrue(NotificationFilter.isListening(true, 0L, 100L, true) { true })
    }

    @Test
    fun gateDoesNotCheckHeadphonesUnlessNeeded() {
        var checked = false
        NotificationFilter.isListening(true, 0L, 100L, false) { checked = true; false }
        assertFalse(checked)
    }

    // Always skipped

    @Test
    fun ownPackageSkipped() {
        assertEquals(SkipReason.OWN_PACKAGE, skipped(decide(n(pkg = own))))
    }

    @Test
    fun ongoingSkipped() {
        assertEquals(SkipReason.ONGOING, skipped(decide(n(ongoing = true))))
        assertEquals(SkipReason.ONGOING, skipped(decide(n(ongoing = true), announce)))
    }

    @Test
    fun groupSummarySkipped() {
        assertEquals(SkipReason.GROUP_SUMMARY, skipped(decide(n(summary = true))))
        assertEquals(SkipReason.GROUP_SUMMARY, skipped(decide(n(summary = true), announce)))
    }

    @Test
    fun emptyNotificationSkipped() {
        assertEquals(SkipReason.EMPTY, skipped(decide(n(title = null, text = null))))
        assertEquals(SkipReason.EMPTY, skipped(decide(n(title = " ", text = ""), announce)))
    }

    // Modes

    @Test
    fun silentSaysNothing() {
        assertEquals(SkipReason.MUTED, skipped(decide(n(), silent)))
    }

    @Test
    fun announceSaysAppName() {
        assertEquals("Notification from WhatsApp", spoken(decide(n(), announce)))
    }

    @Test
    fun announceUsesFallbackLabel() {
        assertEquals("Notification from an app", spoken(decide(n(), announce, label = null)))
        decider = ReaderDecider(own)
        assertEquals("Notification from an app", spoken(decide(n(), announce, label = "  ")))
    }

    @Test
    fun fullReadsTitleAndMessage() {
        assertEquals("WhatsApp. Anna says: Running late, see you soon", spoken(decide(n())))
    }

    @Test
    fun fullWithoutTitle() {
        assertEquals("WhatsApp says: Hello", spoken(decide(n(title = null, text = "Hello"))))
    }

    @Test
    fun fullTitleEqualToAppNameIsDropped() {
        assertEquals("WhatsApp says: Hello", spoken(decide(n(title = "WhatsApp", text = "Hello"))))
    }

    @Test
    fun fullTitleOnly() {
        assertEquals("WhatsApp. Missed call from Bob", spoken(decide(n(title = "Missed call from Bob", text = null))))
    }

    @Test
    fun fullCleansLinksAndWhitespace() {
        val d = decide(n(text = "Look\n\nat https://example.com/x?y=1  now"))
        assertEquals("WhatsApp. Anna says: Look at a link now", spoken(d))
    }

    @Test
    fun fullShortensToMaxLength() {
        val long = "This is the first sentence of a long message. " + "blah ".repeat(60)
        val config = full.copy(maxChars = MaxLength.SHORT.chars)
        val text = spoken(decide(n(text = long), config))
        assertEquals("WhatsApp. Anna says: This is the first sentence of a long message. ... and more", text)
    }

    // Verification codes and code snippets

    @Test
    fun verificationCodeHidden() {
        val d = decide(n(pkg = "com.google.android.apps.messaging", title = "57575", text = "Your verification code is 482913"), label = "Messages")
        assertEquals("Messages sent a verification code", spoken(d))
    }

    @Test
    fun verificationCodeWordingInTitleCounts() {
        val d = decide(n(title = "Your login code", text = "482913"))
        assertEquals("WhatsApp sent a verification code", spoken(d))
    }

    @Test
    fun verificationCodeReadWhenNotHidden() {
        val d = decide(n(text = "Your verification code is 482913"), full.copy(hideCodes = false))
        assertEquals("WhatsApp. Anna says: Your verification code is 482913", spoken(d))
    }

    @Test
    fun codeSnippetSummarized() {
        val d = decide(n(title = "Dev", text = "def add(a, b):\n    return a + b"))
        assertEquals("WhatsApp. Dev sent a code snippet", spoken(d))
    }

    @Test
    fun codeSnippetWithoutTitle() {
        val d = decide(n(title = null, text = "for (int i = 0; i < n; i++) {\n  sum += i;\n}"))
        assertEquals("WhatsApp sent a code snippet", spoken(d))
    }

    @Test
    fun codeReadAnywayWhenConfigured() {
        val d = decide(n(title = "Dev", text = "x == y && z != w;"), full.copy(codeHandling = CodeHandling.READ_ANYWAY))
        assertEquals("WhatsApp. Dev says: x == y && z != w;", spoken(d))
    }

    @Test
    fun proseWithParenthesesIsRead() {
        val d = decide(n(text = "I'll be there in 10 minutes (maybe 15)."))
        assertEquals("WhatsApp. Anna says: I'll be there in 10 minutes (maybe 15).", spoken(d))
    }

    @Test
    fun customPhrasesAreUsed() {
        val fr = Phrases(says = "%1\$s. %2\$s dit : %3\$s", link = "un lien")
        val d = decider.decide(n(text = "va voir https://x.fr"), full, 0L, fr) { "WhatsApp" }
        assertEquals("WhatsApp. Anna dit : va voir un lien", spoken(d))
    }

    // Announce cooldown

    @Test
    fun announceCooldownPerPackage() {
        assertEquals("Notification from WhatsApp", spoken(decide(n(), announce, now = 0L)))
        assertEquals(SkipReason.ANNOUNCE_COOLDOWN, skipped(decide(n(key = "other"), announce, now = 30_000L)))
        assertEquals(SkipReason.ANNOUNCE_COOLDOWN, skipped(decide(n(), announce, now = 59_999L)))
        // Another app is not affected.
        assertEquals("Notification from Gmail", spoken(decide(n(pkg = "com.google.android.gm"), announce, now = 30_000L, label = "Gmail")))
        // After 60 s it announces again.
        assertEquals("Notification from WhatsApp", spoken(decide(n(), announce, now = 60_000L)))
        assertEquals(SkipReason.ANNOUNCE_COOLDOWN, skipped(decide(n(), announce, now = 61_000L)))
    }

    @Test
    fun skippedAnnounceDoesNotExtendCooldown() {
        spoken(decide(n(), announce, now = 0L))
        skipped(decide(n(), announce, now = 50_000L))
        assertEquals("Notification from WhatsApp", spoken(decide(n(), announce, now = 60_000L)))
    }

    @Test
    fun announceCooldownSurvivesClockGoingBackwards() {
        spoken(decide(n(), announce, now = 100_000L))
        // Clock moved back (time zone or manual change): do not stay silent forever.
        assertEquals("Notification from WhatsApp", spoken(decide(n(), announce, now = 10_000L)))
    }

    @Test
    fun announceIgnoresDedupe() {
        spoken(decide(n(), announce, now = 0L))
        assertEquals("Notification from WhatsApp", spoken(decide(n(), announce, now = 120_000L)))
    }

    @Test
    fun customCooldown() {
        decider = ReaderDecider(own, announceCooldownMs = 1_000L)
        spoken(decide(n(), announce, now = 0L))
        skipped(decide(n(), announce, now = 999L))
        spoken(decide(n(), announce, now = 1_000L))
    }

    // Dedupe by key

    @Test
    fun sameTextForSameKeyIsSkipped() {
        spoken(decide(n()))
        assertEquals(SkipReason.DUPLICATE, skipped(decide(n(), now = 5_000_000L)))
    }

    @Test
    fun newTextForSameKeyIsRead() {
        spoken(decide(n(text = "First")))
        assertEquals("WhatsApp. Anna says: Second", spoken(decide(n(text = "Second"))))
        assertEquals(SkipReason.DUPLICATE, skipped(decide(n(text = "Second"))))
    }

    @Test
    fun sameTextForDifferentKeyIsRead() {
        spoken(decide(n(key = "a", text = "ok")))
        assertEquals("WhatsApp. Anna says: ok", spoken(decide(n(key = "b", text = "ok"))))
    }

    @Test
    fun dedupeAppliesToVerificationAndSnippets() {
        spoken(decide(n(text = "Your code is 123456")))
        assertEquals(SkipReason.DUPLICATE, skipped(decide(n(text = "Your code is 123456"))))
    }

    @Test
    fun titleOnlyIsDedupedByTitle() {
        spoken(decide(n(title = "Missed call", text = null)))
        assertEquals(SkipReason.DUPLICATE, skipped(decide(n(title = "Missed call", text = null))))
        spoken(decide(n(title = "2 missed calls", text = null)))
    }

    @Test
    fun sameTextWithNewMessageTimeIsRead() {
        spoken(decide(n(text = "Ok").copy(messageTime = 1_000L)))
        assertEquals(
            SkipReason.DUPLICATE,
            skipped(decide(n(text = "Ok").copy(messageTime = 1_000L))),
        )
        assertEquals(
            "WhatsApp. Anna says: Ok",
            spoken(decide(n(text = "Ok").copy(messageTime = 2_000L))),
        )
    }

    @Test
    fun forgetKeyReadsSameTextAgain() {
        spoken(decide(n(key = "a", text = "Ok")))
        spoken(decide(n(key = "b", text = "Ok")))
        decider.forget("a")
        spoken(decide(n(key = "a", text = "Ok")))
        skipped(decide(n(key = "b", text = "Ok")))
    }

    @Test
    fun skippedNotificationsDoNotRecordDedupe() {
        decide(n(), silent)
        spoken(decide(n()))
    }

    @Test
    fun dedupeIsBoundedAndForgetsOldestKeys() {
        decider = ReaderDecider(own, maxTrackedKeys = 2)
        spoken(decide(n(key = "a", text = "same")))
        spoken(decide(n(key = "b", text = "same")))
        spoken(decide(n(key = "c", text = "same")))
        // "a" was evicted, so it is read again; "c" is still remembered.
        spoken(decide(n(key = "a", text = "same")))
        skipped(decide(n(key = "c", text = "same")))
    }

    @Test
    fun resetClearsState() {
        spoken(decide(n()))
        spoken(decide(n(), announce, now = 0L))
        decider.reset()
        spoken(decide(n()))
        spoken(decide(n(), announce, now = 1L))
    }

    @Test
    fun labelOnlyResolvedWhenSpeaking() {
        var calls = 0
        decider.decide(n(ongoing = true), full, 0L) { calls++; "X" }
        decider.decide(n(), silent, 0L) { calls++; "X" }
        assertEquals(0, calls)
        decider.decide(n(), full, 0L) { calls++; "X" }
        assertEquals(1, calls)
    }

    // fullText directly

    @Test
    fun fullTextWithOnlyAppNameTitleAnnounces() {
        val s = NotificationFilter.fullText("Gmail", "Gmail", null, full)
        assertEquals("Notification from Gmail", s)
    }
}
