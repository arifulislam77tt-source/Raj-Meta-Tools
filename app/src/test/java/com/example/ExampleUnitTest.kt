package com.example

import com.example.data.AppConstants
import com.example.data.SheetFormat
import com.example.data.UserAgentProfile
import com.example.data.local.SavedAccountEntity
import com.example.data.remote.TempMailService
import com.example.ui.MainViewModel
import com.example.util.TotpGenerator
import com.example.util.XlsxExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class ExampleUnitTest {

    @Test
    fun `every country generates a valid random phone number with its dial code`() {
        assertTrue(AppConstants.COUNTRIES.size >= 130)
        for (country in AppConstants.COUNTRIES) {
            val generated = country.generateRandomNumber()
            assertTrue("Missing dial code for ${country.english}", generated.startsWith(country.dialCode))
            assertTrue("Generated number too short for ${country.english}: $generated", generated.length > country.dialCode.length + 4)
        }
    }

    @Test
    fun `xlsx exporter writes Number Password Cookies workbook`() {
        val accounts = listOf(
            SavedAccountEntity(
                id = 1,
                country = "Bangladesh",
                number = "+8801712345678",
                password = "secret&<123>",
                cookies = "c_user=100; xs=abc",
                twoFa = "JBSWY3DPEHPK3PXP",
                savedAt = "27/11/2026 04:02",
                format = SheetFormat.NUMBER_PASSWORD_COOKIES.storageKey
            )
        )
        val out = ByteArrayOutputStream()
        XlsxExporter.writeXlsx(out, accounts, SheetFormat.NUMBER_PASSWORD_COOKIES)

        val entries = unzipEntries(out.toByteArray())
        val workbookXml = entries.getValue("xl/workbook.xml")
        assertTrue(workbookXml.contains("Number Password Cookies"))

        val sheetXml = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheetXml.contains("Number"))
        assertTrue(sheetXml.contains("Cookies"))
        assertTrue(sheetXml.contains("+8801712345678"))
        assertTrue(sheetXml.contains("secret&amp;&lt;123&gt;"))
        assertTrue(sheetXml.contains("c_user=100; xs=abc"))
        assertFalse(sheetXml.contains("JBSWY3DPEHPK3PXP"))
    }

    @Test
    fun `xlsx exporter writes Number Password 2FA workbook`() {
        val accounts = listOf(
            SavedAccountEntity(
                id = 2,
                country = "India",
                number = "+919812345678",
                password = "pass",
                cookies = "c_user=200",
                twoFa = "JBSWY3DPEHPK3PXP",
                savedAt = "27/11/2026 04:10",
                format = SheetFormat.NUMBER_PASSWORD_2FA.storageKey
            )
        )
        val out = ByteArrayOutputStream()
        XlsxExporter.writeXlsx(out, accounts, SheetFormat.NUMBER_PASSWORD_2FA)

        val entries = unzipEntries(out.toByteArray())
        val workbookXml = entries.getValue("xl/workbook.xml")
        assertTrue(workbookXml.contains("Number Password 2FA"))

        val sheetXml = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheetXml.contains("+919812345678"))
        assertTrue(sheetXml.contains("JBSWY3DPEHPK3PXP"))
        assertFalse(sheetXml.contains("c_user=200"))
    }

    @Test
    fun `tempmail service generates address and extracts OTP`() {
        val service = TempMailService()
        val email = service.generateRandomAddress()
        assertTrue(email.endsWith("@llsz.xyz") || email.endsWith("@nitcy.site"))
        assertTrue(Regex("^[a-z][a-z0-9]{9,13}@[a-z0-9.-]+\\.[a-z]{2,}$").matches(email))

        val otp = service.extractOtp("Your Meta confirmation code: Use verification code 492817 to confirm your email.")
        assertEquals("492817", otp)
    }

    @Test
    fun `user agent profiles resolve cleanly without webview marker`() {
        assertEquals(UserAgentProfile.CHROME_PIXEL_8, UserAgentProfile.fromKey(null))
        assertEquals(UserAgentProfile.CHROME_PIXEL_8, UserAgentProfile.fromKey("unknown"))
        assertTrue(UserAgentProfile.entries.size >= 18)
        for (profile in UserAgentProfile.entries) {
            assertEquals(profile, UserAgentProfile.fromKey(profile.storageKey))
            assertFalse("UA must not expose '; wv)' marker", profile.userAgent.contains("; wv)"))
        }
        val first = UserAgentProfile.randomAndroidProfile()
        val second = UserAgentProfile.randomAndroidProfile(exclude = first)
        assertNotEquals(first, second)
        assertTrue(first.isMobileAndroid)
        assertTrue(second.isMobileAndroid)
        val matchedUa = first.buildMatchedUserAgent("148.0.0.0")
        assertTrue(matchedUa.contains("Chrome/148.0.0.0"))
        assertEquals("148", first.matchedChromeMajor("148.0.0.0"))
    }

    @Test
    fun `birth date generators produce valid day month and 2000 to 2005 year`() {
        repeat(50) {
            val day = MainViewModel.randomBirthDay()
            val month = MainViewModel.randomBirthMonth()
            val year = MainViewModel.randomBirthYear()
            assertTrue("Birth day out of range: $day", day in 1..28)
            assertTrue("Birth month out of range: $month", month in 1..12)
            assertTrue("Birth year out of range: $year", year in 2000..2005)
        }
    }

    @Test
    fun `totp generator extracts spaced base32 secret and computes RFC 6238 6-digit code`() {
        val extracted = TotpGenerator.extractBase32Secret("Setup key: JBSW Y3DP EHPK 3PXP ABCD")
        assertEquals("JBSWY3DPEHPK3PXPABCD", extracted)

        // RFC 6238 test secret ("12345678901234567890" -> GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ) at t = 59s => 287082
        val rfcCode = TotpGenerator.generateCode("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", timeMillis = 59_000L)
        assertEquals("287082", rfcCode)
    }

    private fun unzipEntries(bytes: ByteArray): Map<String, String> {
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return entries
    }
}
