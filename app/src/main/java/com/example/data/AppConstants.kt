package com.example.data

import kotlin.random.Random

data class CountryItem(
    val english: String,
    val bengali: String,
    val dialCode: String,
    val prefixes: List<String>,
    val nsnLength: Int
) {
    fun generateRandomNumber(): String {
        val prefix = prefixes.random()
        val remaining = (nsnLength - prefix.length).coerceAtLeast(4)
        val suffix = buildString(remaining) {
            repeat(remaining) {
                append(Random.nextInt(0, 10))
            }
        }
        return "$dialCode$prefix$suffix"
    }
}

data class ProxyConfig(
    val host: String = "",
    val port: String = "",
    val username: String = "",
    val password: String = ""
) {
    fun displayText(): String {
        if (host.isBlank()) return "—"
        return if (port.isNotBlank()) "$host:$port" else host
    }
}

enum class SheetFormat(
    val storageKey: String,
    val title: String,
    val subtitle: String,
    val sheetName: String
) {
    NUMBER_PASSWORD_COOKIES(
        storageKey = "number_password_cookies",
        title = "Number Password Cookies",
        subtitle = "Number • Password • Cookies",
        sheetName = "Number Password Cookies"
    ),
    NUMBER_PASSWORD_2FA(
        storageKey = "number_password_2fa",
        title = "Number Password 2FA",
        subtitle = "Number • Password • 2FA",
        sheetName = "Number Password 2FA"
    );

    companion object {
        fun fromKey(key: String?): SheetFormat =
            entries.firstOrNull { it.storageKey == key } ?: NUMBER_PASSWORD_COOKIES
    }
}

enum class UserAgentProfile(
    val storageKey: String,
    val title: String,
    val subtitle: String,
    val userAgent: String,
    val deviceModel: String,
    val androidVersion: String,
    val chromeMajor: String,
    val hardwareConcurrency: Int,
    val deviceMemoryGb: Int,
    val isMobileAndroid: Boolean = true
) {
    GALAXY_S25_ULTRA(
        storageKey = "galaxy_s25_ultra",
        title = "Galaxy S25 Ultra • Chrome",
        subtitle = "Android 15 • SM-S938B",
        userAgent = "Mozilla/5.0 (Linux; Android 15; SM-S938B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36",
        deviceModel = "SM-S938B",
        androidVersion = "15.0.0",
        chromeMajor = "136",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    GALAXY_S24_ULTRA(
        storageKey = "galaxy_s24_ultra",
        title = "Galaxy S24 Ultra • Chrome",
        subtitle = "Android 15 • SM-S928B",
        userAgent = "Mozilla/5.0 (Linux; Android 15; SM-S928B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36",
        deviceModel = "SM-S928B",
        androidVersion = "15.0.0",
        chromeMajor = "135",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    CHROME_PIXEL_9_PRO(
        storageKey = "chrome_pixel_9_pro",
        title = "Pixel 9 Pro XL • Chrome",
        subtitle = "Android 15 • Pixel 9 Pro XL",
        userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro XL) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36",
        deviceModel = "Pixel 9 Pro XL",
        androidVersion = "15.0.0",
        chromeMajor = "136",
        hardwareConcurrency = 8,
        deviceMemoryGb = 16
    ),
    PIXEL_9(
        storageKey = "pixel_9",
        title = "Pixel 9 • Chrome",
        subtitle = "Android 15 • Pixel 9",
        userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36",
        deviceModel = "Pixel 9",
        androidVersion = "15.0.0",
        chromeMajor = "135",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    ONEPLUS_13(
        storageKey = "oneplus_13",
        title = "OnePlus 13 • Chrome",
        subtitle = "Android 15 • CPH2653",
        userAgent = "Mozilla/5.0 (Linux; Android 15; CPH2653) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36",
        deviceModel = "CPH2653",
        androidVersion = "15.0.0",
        chromeMajor = "136",
        hardwareConcurrency = 8,
        deviceMemoryGb = 16
    ),
    XIAOMI_15_ULTRA(
        storageKey = "xiaomi_15_ultra",
        title = "Xiaomi 15 Ultra • Chrome",
        subtitle = "Android 15 • 25010PN30G",
        userAgent = "Mozilla/5.0 (Linux; Android 15; 25010PN30G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36",
        deviceModel = "25010PN30G",
        androidVersion = "15.0.0",
        chromeMajor = "135",
        hardwareConcurrency = 8,
        deviceMemoryGb = 16
    ),
    CHROME_PIXEL_8(
        storageKey = "chrome_pixel_8",
        title = "Pixel 8 Pro • Chrome",
        subtitle = "Android 15 • Pixel 8 Pro",
        userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36",
        deviceModel = "Pixel 8 Pro",
        androidVersion = "15.0.0",
        chromeMajor = "135",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    VIA_MOBILE(
        storageKey = "via_mobile",
        title = "Pixel 7 • Chrome",
        subtitle = "Android 13 • Pixel 7",
        userAgent = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36",
        deviceModel = "Pixel 7",
        androidVersion = "13.0.0",
        chromeMajor = "130",
        hardwareConcurrency = 8,
        deviceMemoryGb = 8
    ),
    SAMSUNG_INTERNET(
        storageKey = "samsung_internet",
        title = "Samsung Internet 26 • S24+",
        subtitle = "Android 14 • SM-S926B",
        userAgent = "Mozilla/5.0 (Linux; Android 14; SM-S926B) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/26.0 Chrome/122.0.0.0 Mobile Safari/537.36",
        deviceModel = "SM-S926B",
        androidVersion = "14.0.0",
        chromeMajor = "122",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    GALAXY_S23_ULTRA(
        storageKey = "galaxy_s23_ultra",
        title = "Galaxy S23 Ultra • Chrome",
        subtitle = "Android 14 • SM-S918B",
        userAgent = "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36",
        deviceModel = "SM-S918B",
        androidVersion = "14.0.0",
        chromeMajor = "130",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    GALAXY_A55(
        storageKey = "galaxy_a55",
        title = "Galaxy A55 5G • Chrome",
        subtitle = "Android 14 • SM-A556E",
        userAgent = "Mozilla/5.0 (Linux; Android 14; SM-A556E) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        deviceModel = "SM-A556E",
        androidVersion = "14.0.0",
        chromeMajor = "131",
        hardwareConcurrency = 8,
        deviceMemoryGb = 8
    ),
    GALAXY_A35(
        storageKey = "galaxy_a35",
        title = "Galaxy A35 5G • Chrome",
        subtitle = "Android 14 • SM-A356E",
        userAgent = "Mozilla/5.0 (Linux; Android 14; SM-A356E) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0.0.0 Mobile Safari/537.36",
        deviceModel = "SM-A356E",
        androidVersion = "14.0.0",
        chromeMajor = "129",
        hardwareConcurrency = 8,
        deviceMemoryGb = 8
    ),
    ONEPLUS_12(
        storageKey = "oneplus_12",
        title = "OnePlus 12 • Chrome",
        subtitle = "Android 14 • CPH2581",
        userAgent = "Mozilla/5.0 (Linux; Android 14; CPH2581) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        deviceModel = "CPH2581",
        androidVersion = "14.0.0",
        chromeMajor = "131",
        hardwareConcurrency = 8,
        deviceMemoryGb = 16
    ),
    ONEPLUS_NORD_4(
        storageKey = "oneplus_nord_4",
        title = "OnePlus Nord 4 • Chrome",
        subtitle = "Android 14 • CPH2663",
        userAgent = "Mozilla/5.0 (Linux; Android 14; CPH2663) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36",
        deviceModel = "CPH2663",
        androidVersion = "14.0.0",
        chromeMajor = "130",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    XIAOMI_14_ULTRA(
        storageKey = "xiaomi_14_ultra",
        title = "Xiaomi 14 Ultra • Chrome",
        subtitle = "Android 14 • 24030PN60G",
        userAgent = "Mozilla/5.0 (Linux; Android 14; 24030PN60G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        deviceModel = "24030PN60G",
        androidVersion = "14.0.0",
        chromeMajor = "131",
        hardwareConcurrency = 8,
        deviceMemoryGb = 16
    ),
    REDMI_NOTE_13_PRO(
        storageKey = "redmi_note_13_pro",
        title = "Redmi Note 13 Pro+ • Chrome",
        subtitle = "Android 14 • 23090RA98G",
        userAgent = "Mozilla/5.0 (Linux; Android 14; 23090RA98G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36",
        deviceModel = "23090RA98G",
        androidVersion = "14.0.0",
        chromeMajor = "130",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    POCO_F6_PRO(
        storageKey = "poco_f6_pro",
        title = "POCO F6 Pro • Chrome",
        subtitle = "Android 14 • 23113RKC6G",
        userAgent = "Mozilla/5.0 (Linux; Android 14; 23113RKC6G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        deviceModel = "23113RKC6G",
        androidVersion = "14.0.0",
        chromeMajor = "131",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    VIVO_X100_PRO(
        storageKey = "vivo_x100_pro",
        title = "Vivo X100 Pro • Chrome",
        subtitle = "Android 14 • V2324A",
        userAgent = "Mozilla/5.0 (Linux; Android 14; V2324A) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36",
        deviceModel = "V2324A",
        androidVersion = "14.0.0",
        chromeMajor = "130",
        hardwareConcurrency = 8,
        deviceMemoryGb = 16
    ),
    OPPO_FIND_X7(
        storageKey = "oppo_find_x7",
        title = "OPPO Find X7 • Chrome",
        subtitle = "Android 14 • PHZ110",
        userAgent = "Mozilla/5.0 (Linux; Android 14; PHZ110) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        deviceModel = "PHZ110",
        androidVersion = "14.0.0",
        chromeMajor = "131",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    REALME_GT6(
        storageKey = "realme_gt6",
        title = "Realme GT 6 • Chrome",
        subtitle = "Android 14 • RMX3851",
        userAgent = "Mozilla/5.0 (Linux; Android 14; RMX3851) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36",
        deviceModel = "RMX3851",
        androidVersion = "14.0.0",
        chromeMajor = "130",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    MOTOROLA_EDGE_50(
        storageKey = "motorola_edge_50",
        title = "Motorola Edge 50 Pro • Chrome",
        subtitle = "Android 14 • XT2403-2",
        userAgent = "Mozilla/5.0 (Linux; Android 14; XT2403-2) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        deviceModel = "XT2403-2",
        androidVersion = "14.0.0",
        chromeMajor = "131",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12
    ),
    NOTHING_PHONE_2A(
        storageKey = "nothing_phone_2a",
        title = "Nothing Phone (2a) • Chrome",
        subtitle = "Android 14 • A142",
        userAgent = "Mozilla/5.0 (Linux; Android 14; A142) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36",
        deviceModel = "A142",
        androidVersion = "14.0.0",
        chromeMajor = "130",
        hardwareConcurrency = 8,
        deviceMemoryGb = 8
    ),
    IPHONE_SAFARI(
        storageKey = "iphone_safari",
        title = "Mobile Safari • iOS 17",
        subtitle = "iPhone 15 Pro • Alternative iOS",
        userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.6 Mobile/15E148 Safari/604.1",
        deviceModel = "iPhone",
        androidVersion = "17.6.0",
        chromeMajor = "131",
        hardwareConcurrency = 6,
        deviceMemoryGb = 8,
        isMobileAndroid = false
    );

    fun buildMatchedUserAgent(installedChromeVersion: String?): String {
        if (!isMobileAndroid || this == SAMSUNG_INTERNET) return userAgent
        val cleanVer = installedChromeVersion?.trim()?.takeIf {
            Regex("""^\d+(\.\d+){1,3}$""").matches(it)
        } ?: return userAgent
        val osMajor = androidVersion.substringBefore(".")
        return "Mozilla/5.0 (Linux; Android $osMajor; $deviceModel) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$cleanVer Mobile Safari/537.36"
    }

    fun matchedChromeMajor(installedChromeVersion: String?): String {
        val major = installedChromeVersion?.substringBefore(".")?.trim()
        return if (!major.isNullOrBlank() && major.all { it.isDigit() }) major else chromeMajor
    }

    companion object {
        fun fromKey(key: String?): UserAgentProfile =
            entries.firstOrNull { it.storageKey == key } ?: CHROME_PIXEL_8

        fun randomAndroidProfile(
            exclude: UserAgentProfile? = null,
            excludeSet: Set<UserAgentProfile> = emptySet()
        ): UserAgentProfile {
            val pool = entries.filter {
                it.isMobileAndroid && it != SAMSUNG_INTERNET && it != exclude && it !in excludeSet
            }
            return if (pool.isNotEmpty()) pool.random() else entries.first { it.isMobileAndroid && it != SAMSUNG_INTERNET }
        }
    }
}

object AppConstants {
    const val META_SCREEN1_URL =
        "https://auth.meta.com/?waterfall_id=c5511615-5d25-4ff4-a5d1-6d5fb01026c4&redirect_uri=https%3A%2F%2Fauth.meta.com%2Foidc%2F%3Fapp_id%3D1522763855472543%26redirect_uri%3Dhttps%253A%252F%252Fauth.meta.ai%252Fecto%26response_type%3Dcode%26scope%3Dopenid%252Blinking%26state%3DeyJjc3JmX3Rva2VuIjoiem1MdUtFa0J5WXRlaGZCb0F6NlpmQnhLY1pqUEZxY0xNU2NpRnc2dzE5RSIsInJlZGlyZWN0X3RvIjoiaHR0cHM6Ly93d3cubWV0YS5haS9vaWRjL2NhbGxiYWNrP2VudHJ5cG9pbnQ9bG9naW5fbG9nZ2VkX291dF9sYW5kaW5nX2hlYWRlciZ3YXRlcmZhbGxfaWQ9YzU1MTE2MTUtNWQyNS00ZmY0LWE1ZDEtNmQ1ZmIwMTAyNmM0JnN0YXJ0ZWRfYXQ9MTc5NTc2NjkxNTExMSIsInN0YXJ0ZWRfYXQiOjE3OTU3NjY5MTUxMTEsIndhdGVyZmFsbF9pZCI6ImM1NTExNjE1LTVkMjUtNGZmNC1hNWQxLTZkNWZiMDEwMjZjNCIsImVudHJ5cG9pbnQiOiJsb2dpbl9sb2dnZWRfb3V0X2xhbmRpbmdfaGVhZGVyIn0%253D%26waterfall_id%3Dc5511615-5d25-4ff4-a5d1-6d5fb01026c4%26code_challenge%3DxQuDTHDF6J7tfesKWJAp4RJyH5Ads_q7IMOb8q31gss%26code_challenge_method%3DS256&source_app_id=1522763855472543&force_reauth=0&rcs=ATpGrntzFNFCWyCHD9rNqe2dTxcwJzKgfk_5UeldS2tPQQZENxQqHwW4HewE_lYKMwbQUgHcDXLXbvccTPHATlV4EkXWXuyXvkzrlbyVpnvmzNhZvZTLzGxyut9k_pim5LRu-SDbsQWt2GlrfD-tgSUEpjvMHZkY2RuARqRWU0wAzVtzW495ixoutMBBqPHKW0b_i9J1CNtZIUq2qCnCleZ6aB06bUq0zrcqrilI48kgpX3wmc4UfFGt5lyxbfND9xx0wh12z959aIC2jkYITEHTPHs0Ug"

    const val META_SCREEN2_URL = "https://muse.ai/"

    const val TEMPMAIL_BASE_URL = "https://email.yamin.bd"
    const val DEFAULT_TEMPMAIL_USER = "a1xkqmwd7k0vi3140@llsz.xyz"
    const val DEFAULT_TEMPMAIL_DOMAIN = "llsz.xyz"
    const val DEFAULT_TEMPMAIL_INBOX_KEY = "874ebbefe44d69a767990f5746d9d123"

    const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.200 Mobile Safari/537.36"

    const val TELEGRAM_URL = "https://t.me/trustpointbd24"
    const val ABOUT_BLANK = "about:blank"

    val COUNTRIES: List<CountryItem> = listOf(
        CountryItem("Afghanistan", "আফগানিস্তান", "+93", listOf("70", "71", "72", "74", "77", "78", "79"), 9),
        CountryItem("Albania", "আলবেনিয়া", "+355", listOf("67", "68", "69"), 9),
        CountryItem("Algeria", "আলজেরিয়া", "+213", listOf("5", "6", "7"), 9),
        CountryItem("Andorra", "অ্যান্ডোরা", "+376", listOf("3", "4", "6"), 6),
        CountryItem("Angola", "অ্যাঙ্গোলা", "+244", listOf("91", "92", "93", "94"), 9),
        CountryItem("Argentina", "আর্জেন্টিনা", "+54", listOf("911", "9221", "9351"), 11),
        CountryItem("Armenia", "আর্মেনিয়া", "+374", listOf("41", "43", "55", "77", "91", "93", "94", "95", "98", "99"), 8),
        CountryItem("Australia", "অস্ট্রেলিয়া", "+61", listOf("4"), 9),
        CountryItem("Austria", "অস্ট্রিয়া", "+43", listOf("650", "660", "664", "676", "680", "699"), 10),
        CountryItem("Azerbaijan", "আজারবাইজান", "+994", listOf("50", "51", "55", "70", "77"), 9),
        CountryItem("Bahrain", "বাহরাইন", "+973", listOf("32", "33", "34", "36", "38", "39"), 8),
        CountryItem("Bangladesh", "বাংলাদেশ", "+880", listOf("13", "14", "15", "16", "17", "18", "19"), 10),
        CountryItem("Belarus", "বেলারুশ", "+375", listOf("25", "29", "33", "44"), 9),
        CountryItem("Belgium", "বেলজিয়াম", "+32", listOf("45", "46", "47", "48", "49"), 9),
        CountryItem("Bhutan", "ভুটান", "+975", listOf("17", "77"), 8),
        CountryItem("Bolivia", "বলিভিয়া", "+591", listOf("6", "7"), 8),
        CountryItem("Bosnia and Herzegovina", "বসনিয়া ও হার্জেগোভিনা", "+387", listOf("60", "61", "62", "63", "64", "65", "66"), 8),
        CountryItem("Botswana", "বতসোয়ানা", "+267", listOf("71", "72", "73", "74", "75", "76", "77"), 8),
        CountryItem("Brazil", "ব্রাজিল", "+55", listOf("119", "219", "319", "419", "519", "859"), 11),
        CountryItem("Brunei", "ব্রুনাই", "+673", listOf("7", "8"), 7),
        CountryItem("Bulgaria", "বুলগেরিয়া", "+359", listOf("87", "88", "89", "98"), 9),
        CountryItem("Cambodia", "কম্বোডিয়া", "+855", listOf("10", "11", "12", "15", "16", "17", "69", "70", "77", "81", "85", "86", "87", "88", "89", "92", "93", "95", "96", "97"), 9),
        CountryItem("Cameroon", "ক্যামেরুন", "+237", listOf("65", "66", "67", "68", "69"), 9),
        CountryItem("Canada", "কানাডা", "+1", listOf("204", "226", "236", "249", "250", "289", "306", "343", "403", "416", "418", "437", "438", "450", "514", "519", "587", "604", "613", "647", "778", "780", "905"), 10),
        CountryItem("Chile", "চিলি", "+56", listOf("9"), 9),
        CountryItem("China", "চীন", "+86", listOf("13", "15", "17", "18", "19"), 11),
        CountryItem("Colombia", "কলম্বিয়া", "+57", listOf("300", "301", "310", "311", "312", "313", "314", "315", "320", "321"), 10),
        CountryItem("Costa Rica", "কোস্টারিকা", "+506", listOf("6", "7", "8"), 8),
        CountryItem("Croatia", "ক্রোয়েশিয়া", "+385", listOf("91", "92", "95", "97", "98", "99"), 9),
        CountryItem("Cuba", "কিউবা", "+53", listOf("5"), 8),
        CountryItem("Cyprus", "সাইপ্রাস", "+357", listOf("94", "95", "96", "97", "99"), 8),
        CountryItem("Czech Republic", "চেক প্রজাতন্ত্র", "+420", listOf("601", "602", "603", "604", "605", "606", "607", "608", "72", "73", "77"), 9),
        CountryItem("Denmark", "ডেনমার্ক", "+45", listOf("2", "3", "4", "5", "6", "7", "8", "9"), 8),
        CountryItem("Dominican Republic", "ডোমিনিকান প্রজাতন্ত্র", "+1", listOf("809", "829", "849"), 10),
        CountryItem("Ecuador", "ইকুয়েডর", "+593", listOf("96", "97", "98", "99"), 9),
        CountryItem("Egypt", "মিশর", "+20", listOf("10", "11", "12", "15"), 10),
        CountryItem("El Salvador", "এল সালভাদর", "+503", listOf("6", "7"), 8),
        CountryItem("Estonia", "এস্তোনিয়া", "+372", listOf("5"), 8),
        CountryItem("Ethiopia", "ইথিওপিয়া", "+251", listOf("9"), 9),
        CountryItem("Finland", "ফিনল্যান্ড", "+358", listOf("40", "41", "44", "45", "50"), 9),
        CountryItem("France", "ফ্রান্স", "+33", listOf("6", "7"), 9),
        CountryItem("Georgia", "জর্জিয়া", "+995", listOf("55", "57", "59"), 9),
        CountryItem("Germany", "জার্মানি", "+49", listOf("151", "152", "157", "159", "160", "162", "163", "170", "171", "172", "173", "174", "175", "176", "177", "178", "179"), 11),
        CountryItem("Ghana", "ঘানা", "+233", listOf("20", "23", "24", "25", "26", "27", "50", "54", "55", "57", "59"), 9),
        CountryItem("Greece", "গ্রিস", "+30", listOf("69"), 10),
        CountryItem("Guatemala", "গুয়াতেমালা", "+502", listOf("3", "4", "5"), 8),
        CountryItem("Honduras", "হন্ডুরাস", "+504", listOf("3", "8", "9"), 8),
        CountryItem("Hong Kong", "হংকং", "+852", listOf("5", "6", "9"), 8),
        CountryItem("Hungary", "হাঙ্গেরি", "+36", listOf("20", "30", "31", "50", "70"), 9),
        CountryItem("Iceland", "আইসল্যান্ড", "+354", listOf("6", "7", "8"), 7),
        CountryItem("India", "ভারত", "+91", listOf("6", "7", "8", "9"), 10),
        CountryItem("Indonesia", "ইন্দোনেশিয়া", "+62", listOf("811", "812", "813", "815", "817", "818", "819", "821", "822", "852", "853", "856", "857", "858", "877", "878"), 11),
        CountryItem("Iran", "ইরান", "+98", listOf("91", "92", "93", "99"), 10),
        CountryItem("Iraq", "ইরাক", "+964", listOf("75", "77", "78", "79"), 10),
        CountryItem("Ireland", "আয়ারল্যান্ড", "+353", listOf("83", "85", "86", "87", "89"), 9),
        CountryItem("Israel", "ইসরায়েল", "+972", listOf("50", "52", "53", "54", "55", "58"), 9),
        CountryItem("Italy", "ইতালি", "+39", listOf("32", "33", "34", "35", "36", "37", "38", "39"), 10),
        CountryItem("Jamaica", "জ্যামাইকা", "+1", listOf("876", "658"), 10),
        CountryItem("Japan", "জাপান", "+81", listOf("70", "80", "90"), 10),
        CountryItem("Jordan", "জর্ডান", "+962", listOf("77", "78", "79"), 9),
        CountryItem("Kazakhstan", "কাজাখস্তান", "+7", listOf("700", "701", "702", "705", "707", "708", "747", "771", "775", "776", "777", "778"), 10),
        CountryItem("Kenya", "কেনিয়া", "+254", listOf("70", "71", "72", "74", "75", "76", "77", "78", "79"), 9),
        CountryItem("Kuwait", "কুয়েত", "+965", listOf("5", "6", "9"), 8),
        CountryItem("Kyrgyzstan", "কিরগিজস্তান", "+996", listOf("50", "55", "70", "75", "77"), 9),
        CountryItem("Laos", "লাওস", "+856", listOf("205", "207", "209"), 10),
        CountryItem("Latvia", "লাটভিয়া", "+371", listOf("2"), 8),
        CountryItem("Lebanon", "লেবানন", "+961", listOf("3", "70", "71", "76", "78", "79", "81"), 8),
        CountryItem("Libya", "লিবিয়া", "+218", listOf("91", "92", "94", "95"), 9),
        CountryItem("Lithuania", "লিথুয়ানিয়া", "+370", listOf("6"), 8),
        CountryItem("Luxembourg", "লুক্সেমবার্গ", "+352", listOf("621", "661", "691"), 9),
        CountryItem("Macau", "মাকাও", "+853", listOf("6"), 8),
        CountryItem("Malaysia", "মালয়েশিয়া", "+60", listOf("10", "11", "12", "13", "14", "16", "17", "18", "19"), 9),
        CountryItem("Maldives", "মালদ্বীপ", "+960", listOf("7", "9"), 7),
        CountryItem("Malta", "মাল্টা", "+356", listOf("77", "79", "98", "99"), 8),
        CountryItem("Mexico", "মেক্সিকো", "+52", listOf("55", "56", "33", "81"), 10),
        CountryItem("Moldova", "মলদোভা", "+373", listOf("6", "7"), 8),
        CountryItem("Monaco", "মোনাকো", "+377", listOf("4", "6"), 8),
        CountryItem("Mongolia", "মঙ্গোলিয়া", "+976", listOf("8", "9"), 8),
        CountryItem("Montenegro", "মন্টিনিগ্রো", "+382", listOf("67", "68", "69"), 8),
        CountryItem("Morocco", "মরক্কো", "+212", listOf("6", "7"), 9),
        CountryItem("Mozambique", "মোজাম্বিক", "+258", listOf("82", "83", "84", "85", "86", "87"), 9),
        CountryItem("Myanmar", "মিয়ানমার", "+95", listOf("92", "94", "96", "97", "99"), 9),
        CountryItem("Nepal", "নেপাল", "+977", listOf("980", "981", "982", "984", "985", "986"), 10),
        CountryItem("Netherlands", "নেদারল্যান্ডস", "+31", listOf("6"), 9),
        CountryItem("New Zealand", "নিউজিল্যান্ড", "+64", listOf("21", "22", "27", "29"), 9),
        CountryItem("Nicaragua", "নিকারাগুয়া", "+505", listOf("5", "7", "8"), 8),
        CountryItem("Nigeria", "নাইজেরিয়া", "+234", listOf("70", "80", "81", "90", "91"), 10),
        CountryItem("North Macedonia", "উত্তর মেসিডোনিয়া", "+389", listOf("70", "71", "72", "75", "76", "77", "78"), 8),
        CountryItem("Norway", "নরওয়ে", "+47", listOf("4", "9"), 8),
        CountryItem("Oman", "ওমান", "+968", listOf("7", "9"), 8),
        CountryItem("Pakistan", "পাকিস্তান", "+92", listOf("30", "31", "32", "33", "34"), 10),
        CountryItem("Panama", "পানামা", "+507", listOf("6"), 8),
        CountryItem("Paraguay", "প্যারাগুয়ে", "+595", listOf("96", "97", "98", "99"), 9),
        CountryItem("Peru", "পেরু", "+51", listOf("9"), 9),
        CountryItem("Philippines", "ফিলিপাইন", "+63", listOf("905", "906", "915", "916", "917", "918", "919", "920", "927", "935", "945", "955", "975", "995"), 10),
        CountryItem("Poland", "পোল্যান্ড", "+48", listOf("50", "51", "53", "57", "60", "66", "69", "72", "73", "78", "79", "88"), 9),
        CountryItem("Portugal", "পর্তুগাল", "+351", listOf("91", "92", "93", "96"), 9),
        CountryItem("Qatar", "কাতার", "+974", listOf("3", "5", "6", "7"), 8),
        CountryItem("Romania", "রোমানিয়া", "+40", listOf("72", "73", "74", "75", "76", "77", "78"), 9),
        CountryItem("Russia", "রাশিয়া", "+7", listOf("903", "905", "910", "915", "916", "925", "926", "960", "965", "985", "999"), 10),
        CountryItem("Saudi Arabia", "সৌদি আরব", "+966", listOf("50", "53", "54", "55", "56", "58", "59"), 9),
        CountryItem("Senegal", "সেনেগাল", "+221", listOf("70", "76", "77", "78"), 9),
        CountryItem("Serbia", "সার্বিয়া", "+381", listOf("60", "61", "62", "63", "64", "65", "66", "69"), 9),
        CountryItem("Singapore", "সিঙ্গাপুর", "+65", listOf("8", "9"), 8),
        CountryItem("Slovakia", "স্লোভাকিয়া", "+421", listOf("90", "91", "94", "95"), 9),
        CountryItem("Slovenia", "স্লোভেনিয়া", "+386", listOf("30", "31", "40", "41", "51", "70"), 8),
        CountryItem("South Africa", "দক্ষিণ আফ্রিকা", "+27", listOf("60", "61", "62", "71", "72", "73", "74", "76", "78", "79", "81", "82", "83", "84"), 9),
        CountryItem("South Korea", "দক্ষিণ কোরিয়া", "+82", listOf("10"), 10),
        CountryItem("Spain", "স্পেন", "+34", listOf("6", "7"), 9),
        CountryItem("Sri Lanka", "শ্রীলঙ্কা", "+94", listOf("70", "71", "72", "75", "76", "77", "78"), 9),
        CountryItem("Sudan", "সুদান", "+249", listOf("91", "92", "96", "99"), 9),
        CountryItem("Sweden", "সুইডেন", "+46", listOf("70", "72", "73", "76", "79"), 9),
        CountryItem("Switzerland", "সুইজারল্যান্ড", "+41", listOf("76", "77", "78", "79"), 9),
        CountryItem("Syria", "সিরিয়া", "+963", listOf("93", "94", "95", "96", "98", "99"), 9),
        CountryItem("Taiwan", "তাইওয়ান", "+886", listOf("9"), 9),
        CountryItem("Tanzania", "তানজানিয়া", "+255", listOf("65", "67", "68", "71", "74", "75", "76", "78"), 9),
        CountryItem("Thailand", "থাইল্যান্ড", "+66", listOf("6", "8", "9"), 9),
        CountryItem("Tunisia", "তিউনিসিয়া", "+216", listOf("2", "4", "5", "9"), 8),
        CountryItem("Turkey", "তুরস্ক", "+90", listOf("50", "53", "54", "55"), 10),
        CountryItem("Uganda", "উগান্ডা", "+256", listOf("70", "75", "77", "78", "79"), 9),
        CountryItem("Ukraine", "ইউক্রেন", "+380", listOf("50", "63", "66", "67", "68", "73", "93", "95", "96", "97", "98", "99"), 9),
        CountryItem("United Arab Emirates", "সংযুক্ত আরব আমিরাত", "+971", listOf("50", "52", "54", "55", "56", "58"), 9),
        CountryItem("United Kingdom", "যুক্তরাজ্য", "+44", listOf("74", "75", "77", "78", "79"), 10),
        CountryItem("United States", "যুক্তরাষ্ট্র", "+1", listOf("201", "202", "212", "213", "305", "310", "312", "347", "404", "415", "469", "512", "617", "646", "702", "713", "718", "818", "917", "929"), 10),
        CountryItem("Uruguay", "উরুগুয়ে", "+598", listOf("91", "92", "94", "95", "98", "99"), 8),
        CountryItem("Uzbekistan", "উজবেকিস্তান", "+998", listOf("90", "91", "93", "94", "95", "97", "99"), 9),
        CountryItem("Venezuela", "ভেনেজুয়েলা", "+58", listOf("412", "414", "416", "424", "426"), 10),
        CountryItem("Vietnam", "ভিয়েতনাম", "+84", listOf("3", "5", "7", "8", "9"), 9),
        CountryItem("Yemen", "ইয়েমেন", "+967", listOf("70", "71", "73", "77"), 9),
        CountryItem("Zambia", "জাম্বিয়া", "+260", listOf("76", "77", "95", "96", "97"), 9),
        CountryItem("Zimbabwe", "জিম্বাবুয়ে", "+263", listOf("71", "73", "77", "78"), 9)
    )

    fun findCountry(name: String?): CountryItem? =
        if (name.isNullOrBlank()) null else COUNTRIES.firstOrNull { it.english == name }
}
