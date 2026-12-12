package app.drivereader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTextTest {

    // looksLikeCode: true cases

    @Test
    fun codeFenceIsCode() {
        assertTrue(SpeechText.looksLikeCode("Look:\n```\nval x = 1\n```"))
    }

    @Test
    fun pythonFunctionIsCode() {
        assertTrue(SpeechText.looksLikeCode("def add(a, b):\n    return a + b"))
    }

    @Test
    fun kotlinFunctionIsCode() {
        assertTrue(SpeechText.looksLikeCode("fun main() {\n    println(\"hi\")\n}"))
    }

    @Test
    fun cForLoopIsCode() {
        assertTrue(SpeechText.looksLikeCode("for (int i = 0; i < n; i++) {\n  sum += i;\n}"))
    }

    @Test
    fun javascriptOneLinerIsCode() {
        assertTrue(SpeechText.looksLikeCode("const total = items.reduce((a, b) => a + b, 0);"))
    }

    @Test
    fun conditionWithCallsIsCode() {
        assertTrue(SpeechText.looksLikeCode("if (user != null && user.isActive()) { login(user); }"))
    }

    @Test
    fun sqlIsCode() {
        assertTrue(SpeechText.looksLikeCode("SELECT name, email FROM users WHERE id = 5"))
    }

    @Test
    fun includeIsCode() {
        assertTrue(SpeechText.looksLikeCode("#include <stdio.h>\nint main() { printf(\"hi\"); }"))
    }

    @Test
    fun consoleLogIsCode() {
        assertTrue(SpeechText.looksLikeCode("try console.log(result) there"))
    }

    @Test
    fun htmlIsCode() {
        assertTrue(SpeechText.looksLikeCode("<div class=\"card\">Hello</div>"))
    }

    @Test
    fun javaMethodIsCode() {
        assertTrue(SpeechText.looksLikeCode("public static void main(String[] args)"))
    }

    @Test
    fun importsAreCode() {
        assertTrue(SpeechText.looksLikeCode("import java.util.List;\nimport java.util.Map;\nList<String> names = new ArrayList<>();"))
    }

    // looksLikeCode: false cases

    @Test
    fun plainProseIsNotCode() {
        assertFalse(SpeechText.looksLikeCode("Hey, are we still on for dinner tonight?"))
    }

    @Test
    fun proseWithParenthesesIsNotCode() {
        assertFalse(SpeechText.looksLikeCode("I'll be there in 10 minutes (maybe 15 if traffic is bad)."))
        assertFalse(SpeechText.looksLikeCode("Can you grab milk (the oat one) and eggs? Thanks!"))
        assertFalse(SpeechText.looksLikeCode("Meeting at 3:00 (room 4B); bring your laptop."))
        assertFalse(SpeechText.looksLikeCode("Score: 3-2 (final). What a game (honestly)!"))
    }

    @Test
    fun emoticonsAreNotCode() {
        assertFalse(SpeechText.looksLikeCode("lol :) see you later ;)"))
        assertFalse(SpeechText.looksLikeCode("I scored 5/10 on the quiz :( so sad"))
    }

    @Test
    fun linksAreNotCode() {
        assertFalse(SpeechText.looksLikeCode("Check this out https://example.com/watch?v=abc&list=xyz&t=10 (so funny)"))
        assertFalse(SpeechText.looksLikeCode("Your order #12345 has shipped. Track it at www.shop.com/track?id=12345&ref=email"))
    }

    @Test
    fun multiLineEmailIsNotCode() {
        val email = "Re: Q3 report (draft)\nHi team,\nPlease review the attached [draft] before Friday.\nThanks, Sam"
        assertFalse(SpeechText.looksLikeCode(email))
    }

    @Test
    fun proseWithCodeWordsIsNotCode() {
        assertFalse(SpeechText.looksLikeCode("Please return the book to the public library by Friday."))
        assertFalse(SpeechText.looksLikeCode("Let me know if the class is cancelled (again)."))
    }

    @Test
    fun blankIsNotCode() {
        assertFalse(SpeechText.looksLikeCode(""))
        assertFalse(SpeechText.looksLikeCode("   \n "))
    }

    // clean

    @Test
    fun cleanReplacesLinks() {
        assertEquals("Look at a link now", SpeechText.clean("Look at https://example.com/a?b=c now"))
        assertEquals("Look at a link.", SpeechText.clean("Look at www.example.com/page."))
        assertEquals("a link and a link", SpeechText.clean("http://a.io and HTTPS://B.IO/x"))
    }

    @Test
    fun cleanKeepsPunctuationAfterLink() {
        assertEquals("See a link, then call me.", SpeechText.clean("See https://x.com/y, then call me."))
        assertEquals("(a link)", SpeechText.clean("(https://x.com/y)"))
    }

    @Test
    fun cleanCollapsesWhitespace() {
        assertEquals("one two three", SpeechText.clean("  one\n\n two\t\tthree  "))
    }

    @Test
    fun cleanUsesCustomLinkWord() {
        assertEquals("open un lien", SpeechText.clean("open https://x.fr", linkWord = "un lien"))
    }

    // shorten

    @Test
    fun shortenLeavesShortTextAlone() {
        assertEquals("Short message.", SpeechText.shorten("Short message.", 120))
        val exact = "a".repeat(120)
        assertEquals(exact, SpeechText.shorten(exact, 120))
    }

    @Test
    fun shortenCutsAtSentenceEnd() {
        val text = "First sentence is here. Second sentence goes on and on and on for a while."
        assertEquals("First sentence is here. ... and more", SpeechText.shorten(text, 40))
    }

    @Test
    fun shortenUsesLastSentenceEndInsideLimit() {
        val text = "One. Two is here! Three is a question? Four keeps going much longer than allowed."
        assertEquals("One. Two is here! Three is a question? ... and more", SpeechText.shorten(text, 50))
    }

    @Test
    fun shortenFallsBackToWordWhenSentenceEndTooEarly() {
        val text = "Hi. This is a really long message without any other stops at all here"
        // Sentence end at index 2 is not more than a third of 30, so cut at a word.
        assertEquals("Hi. This is a really long ... and more", SpeechText.shorten(text, 30))
    }

    @Test
    fun shortenCutsAtWordBoundary() {
        val text = "the quick brown fox jumps over the lazy dog again and again"
        assertEquals("the quick brown fox ... and more", SpeechText.shorten(text, 22))
    }

    @Test
    fun shortenKeepsWholeWordWhenLimitFallsOnSpace() {
        val text = "alpha beta gamma delta"
        assertEquals("alpha beta ... and more", SpeechText.shorten(text, 10))
    }

    @Test
    fun shortenDropsTrailingComma() {
        val text = "apples, pears, plums, cherries and many other fruits"
        assertEquals("apples, pears, plums ... and more", SpeechText.shorten(text, 22))
    }

    @Test
    fun shortenIgnoresDecimalPoints() {
        val text = "The price went up 3.5 percent today and analysts expect more"
        assertEquals("The price went up 3.5 percent ... and more", SpeechText.shorten(text, 30))
    }

    @Test
    fun shortenHardCutsWithoutSpaces() {
        val text = "x".repeat(50)
        assertEquals("x".repeat(10) + " ... and more", SpeechText.shorten(text, 10))
    }

    @Test
    fun shortenUsesCustomMoreWords() {
        assertEquals("one two ... et plus", SpeechText.shorten("one two three four", 9, moreWords = "et plus"))
    }

    @Test
    fun shortenRespectsMaxLengthPresets() {
        val text = "word ".repeat(200).trim()
        for (max in listOf(120, 250, 500)) {
            val out = SpeechText.shorten(text, max)
            assertTrue(out.endsWith(" ... and more"))
            assertTrue(out.removeSuffix(" ... and more").length <= max)
        }
    }

    // isVerificationCode

    @Test
    fun verificationCodesDetected() {
        assertTrue(SpeechText.isVerificationCode("Your verification code is 482913"))
        assertTrue(SpeechText.isVerificationCode("123456 is your WhatsApp code. Don't share it."))
        assertTrue(SpeechText.isVerificationCode("Use OTP 7781 to log in"))
        assertTrue(SpeechText.isVerificationCode("G-482913 is your Google verification code."))
        assertTrue(SpeechText.isVerificationCode("Your login code: 123-456"))
        assertTrue(SpeechText.isVerificationCode("Your one-time passcode is 12345678"))
        assertTrue(SpeechText.isVerificationCode("Enter PIN 9921 to verify"))
    }

    @Test
    fun nonCodesNotDetected() {
        assertFalse(SpeechText.isVerificationCode("See you at 5 for the code review"))
        assertFalse(SpeechText.isVerificationCode("Your package 12345 has shipped"))
        assertFalse(SpeechText.isVerificationCode("The code is 12"))
        assertFalse(SpeechText.isVerificationCode("Call the office about the code, 5551234567"))
        assertFalse(SpeechText.isVerificationCode("Barcode scanner 4421 is broken"))
        assertFalse(SpeechText.isVerificationCode("The code costs 1500.50 dollars"))
        assertFalse(SpeechText.isVerificationCode(""))
    }
}
