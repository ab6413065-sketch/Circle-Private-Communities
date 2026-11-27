package com.example

import com.example.core.CryptoUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun inviteLinkNormalizationAndHashing_areConsistent() {
        val code = "CIR-AB12-CD34"
        val link = CryptoUtils.buildInviteLink(code)
        assertEquals("https://circle.app/invite/CIR-AB12-CD34", link)
        assertEquals(CryptoUtils.hashInviteCode(code), CryptoUtils.hashInviteCode(link))
        assertEquals(64, CryptoUtils.hashInviteCode(code).length)
    }

    @Test
    fun passcodeHashing_normalizesCaseAndWhitespace() {
        val h1 = CryptoUtils.hashPasscode("ab12-cd34")
        val h2 = CryptoUtils.hashPasscode("  AB12-CD34  ")
        assertEquals(h1, h2)
        assertNotEquals(h1, CryptoUtils.hashInviteCode("AB12-CD34"))
    }

    @Test
    fun generatedCodes_matchExpectedFormat() {
        val invite = CryptoUtils.generateInviteCode()
        val passcode = CryptoUtils.generatePasscode()
        assertTrue(invite.startsWith("CIR-"))
        assertEquals(9, passcode.length)
    }
}
