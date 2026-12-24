package com.jarvis.ai

import com.jarvis.ai.core.CommandParser
import com.jarvis.ai.core.TextNormalizer
import com.jarvis.ai.model.ParsedCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {

    @Test
    fun detectsWakeWordInEnglishAndRomanUrdu() {
        assertTrue(TextNormalizer.containsWakeWord("Hey Jarvis WhatsApp kholo"))
        assertTrue(TextNormalizer.containsWakeWord("jarves Ali ko call karo"))
    }

    @Test
    fun parsesAppLaunchCommands() {
        val cmd1 = CommandParser.parse("Hey Jarvis, WhatsApp kholo")
        assertTrue(cmd1 is ParsedCommand.OpenApp)
        assertEquals("whatsapp", (cmd1 as ParsedCommand.OpenApp).query)

        val cmd2 = CommandParser.parse("Jarvis, Instagram chalao")
        assertTrue(cmd2 is ParsedCommand.OpenApp)
        assertEquals("instagram", (cmd2 as ParsedCommand.OpenApp).query)

        val cmd3 = CommandParser.parse("Jarvis, Facebook open karo")
        assertTrue(cmd3 is ParsedCommand.OpenApp)
        assertEquals("facebook", (cmd3 as ParsedCommand.OpenApp).query)
    }

    @Test
    fun parsesCallAndNumberLookupCommands() {
        val call1 = CommandParser.parse("Jarvis Ali ko call karo")
        assertTrue(call1 is ParsedCommand.CallContact)
        assertEquals("ali", (call1 as ParsedCommand.CallContact).query)

        val call2 = CommandParser.parse("Jarvis Abu ko phone lagao")
        assertTrue(call2 is ParsedCommand.CallContact)
        assertEquals("abu", (call2 as ParsedCommand.CallContact).query)

        val lookup = CommandParser.parse("Jarvis Ali ka mobile number batao")
        assertTrue(lookup is ParsedCommand.LookupNumber)
        assertEquals("ali", (lookup as ParsedCommand.LookupNumber).query)
    }

    @Test
    fun parsesUrduScriptCommands() {
        val cmd = CommandParser.parse("واٹس ایپ کھولو")
        assertTrue(cmd is ParsedCommand.OpenApp)
        assertEquals("whatsapp", (cmd as ParsedCommand.OpenApp).query)
    }

    @Test
    fun parsesMusicSearchAndPlaybackControls() {
        val playlist = CommandParser.parse("Jarvis, play my playlist.")
        assertTrue(playlist is ParsedCommand.PlayMusic)
        assertEquals("my playlist", (playlist as ParsedCommand.PlayMusic).query)

        val punjabi = CommandParser.parse("Jarvis, play Punjabi music on Spotify")
        assertTrue(punjabi is ParsedCommand.PlayMusic)
        assertEquals("punjabi music", (punjabi as ParsedCommand.PlayMusic).query)
        assertEquals("spotify", punjabi.let { (it as ParsedCommand.PlayMusic).appHint })

        val next = CommandParser.parse("Jarvis, agla gana chalao.")
        assertTrue(next is ParsedCommand.MusicControl)
        assertEquals(com.jarvis.ai.model.MusicControlAction.NEXT, (next as ParsedCommand.MusicControl).action)

        val stop = CommandParser.parse("Jarvis, music band karo.")
        assertTrue(stop is ParsedCommand.MusicControl)
        assertEquals(com.jarvis.ai.model.MusicControlAction.PAUSE, (stop as ParsedCommand.MusicControl).action)
    }
}
