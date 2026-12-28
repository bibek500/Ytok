package com.example.core

import java.text.DecimalFormat
import java.util.Locale

data class CountryOption(
    val code: String,
    val name: String,
    val currency: String,
    val symbol: String,
    val timezone: String,
    val flag: String,
    // Indicative exchange rate: 1 NPR -> local currency (clearly labeled as reference rate in UI)
    val nprToLocalRate: Double,
)

data class LanguageOption(
    val code: String,
    val label: String,
    val nativeLabel: String,
)

object YtokGlobalConfig {
    val countries = listOf(
        CountryOption("NP", "Nepal", "NPR", "रू", "Asia/Kathmandu (NPT)", "NP", 1.0),
        CountryOption("IN", "India", "INR", "₹", "Asia/Kolkata (IST)", "IN", 0.625),
        CountryOption("US", "USA", "USD", "$", "America/New_York (EST)", "US", 0.0074),
        CountryOption("GB", "UK", "GBP", "£", "Europe/London (GMT)", "GB", 0.0058),
        CountryOption("AU", "Australia", "AUD", "A$", "Australia/Sydney (AEST)", "AU", 0.0114),
        CountryOption("CA", "Canada", "CAD", "C$", "America/Toronto (EST)", "CA", 0.0103),
        CountryOption("JP", "Japan", "JPY", "¥", "Asia/Tokyo (JST)", "JP", 1.13),
        CountryOption("AE", "UAE", "AED", "AED ", "Asia/Dubai (GST)", "AE", 0.0272),
        CountryOption("GL", "Global", "USD", "$", "UTC", "GL", 0.0074),
    )

    val languages = listOf(
        LanguageOption("EN", "English", "English"),
        LanguageOption("NE", "Nepali", "नेपाली"),
        LanguageOption("HI", "Hindi", "हिन्दी"),
    )

    fun countryByNameOrCode(value: String): CountryOption {
        return countries.firstOrNull {
            it.name.equals(value, ignoreCase = true) || it.code.equals(value, ignoreCase = true)
        } ?: countries.first()
    }

    fun formatMoney(amountNpr: Double, countryName: String): String {
        val country = countryByNameOrCode(countryName)
        val converted = amountNpr * country.nprToLocalRate
        val formatter = if (country.currency == "JPY") {
            DecimalFormat("#,##0")
        } else {
            DecimalFormat("#,##0.00")
        }
        return if (country.currency == "NPR") {
            "NPR ${DecimalFormat("#,##0.##").format(amountNpr)}"
        } else {
            "${country.symbol}${formatter.format(converted)}"
        }
    }

    fun formatNpr(amountNpr: Double): String {
        return "NPR ${DecimalFormat("#,##0.##").format(amountNpr)}"
    }

    fun formatDualCurrency(amountNpr: Double, countryName: String): String {
        val country = countryByNameOrCode(countryName)
        val base = formatNpr(amountNpr)
        return if (country.currency == "NPR") base else "$base (${formatMoney(amountNpr, countryName)})"
    }
}

data class YtokStrings(
    val navHome: String,
    val navDiscover: String,
    val navCreate: String,
    val navLive: String,
    val navProfile: String,
    val tabTrending: String,
    val tabFollowing: String,
    val tabForYou: String,
    val searchPlaceholder: String,
    val goLive: String,
    val follow: String,
    val following: String,
    val wallet: String,
    val monetization: String,
    val settings: String,
    val messages: String,
    val notifications: String,
    val adminPanel: String,
    val editProfile: String,
    val publishPost: String,
    val saveDraft: String,
    val signInGoogle: String,
    val signInPhone: String,
    val phoneLoginTitle: String,
    val phonePlaceholder: String,
    val sendOtp: String,
    val otpTitle: String,
    val verifyOtp: String,
    val resendOtp: String,
    val changeNumber: String,
    val authNoticePhone: String,
    val signOut: String,
    val verifiedApply: String,
    val withdrawRequest: String,
    val musicLibrary: String,
    val liveRoomsTitle: String,
    val liveLocked: String,
    val walletTitle: String,
    val withdrawLabel: String,
    val buyCoinsLabel: String,
    val totalEarnings: String,
    val pendingLabel: String,
    val videoIncome: String,
    val giftIncome: String,
    val creatorStudio: String,
    val followersLabel: String,
    val followingLabel: String,
    val likesLabel: String,
    val languageSection: String,
    val countrySection: String,
    val appearanceSection: String,
    val privacySection: String,
    val exportData: String,
    val deleteAccountData: String,
)

object YtokLocalizer {
    fun strings(languageCode: String): YtokStrings = when (languageCode.uppercase(Locale.ROOT)) {
        "NE" -> YtokStrings(
            navHome = "होम",
            navDiscover = "खोज",
            navCreate = "बनाउनुहोस्",
            navLive = "लाइभ",
            navProfile = "प्रोफाइल",
            tabTrending = "ट्रेन्डिङ",
            tabFollowing = "फलोइङ",
            tabForYou = "तपाईंको लागि",
            searchPlaceholder = "भिडियो, क्रिएटर, संगीत वा ह्यासट्याग खोज्नुहोस्",
            goLive = "लाइभ जानुहोस्",
            follow = "फलो",
            following = "फलो गरियो",
            wallet = "वालेट",
            monetization = "मोनेटाइजेशन",
            settings = "सेटिङ्स",
            messages = "सन्देश",
            notifications = "सूचना",
            adminPanel = "एडमिन",
            editProfile = "प्रोफाइल सम्पादन",
            publishPost = "प्रकाशित गर्नुहोस्",
            saveDraft = "ड्राफ्ट सेभ",
            signInGoogle = "Google बाट साइन इन गर्नुहोस्",
            signInPhone = "नेपाली फोन (+977)",
            phoneLoginTitle = "नेपाली मोबाइल नम्बर",
            phonePlaceholder = "98XXXXXXXX वा 97XXXXXXXX",
            sendOtp = "OTP पठाउनुहोस्",
            otpTitle = "६ अङ्कको OTP कोड",
            verifyOtp = "प्रमाणीकरण गरी लगइन गर्नुहोस्",
            resendOtp = "पुनः OTP",
            changeNumber = "नम्बर बदल्नुहोस्",
            authNoticePhone = "SMS OTP Firebase Phone Auth बाट सुरक्षित रूपमा पठाइन्छ। Firebase Console मा Phone provider र Nepal (+977) SMS अन हुनुपर्छ।",
            signOut = "लगआउट",
            verifiedApply = "ब्लू टिक आवेदन",
            withdrawRequest = "रकम निकासी अनुरोध",
            musicLibrary = "संगीत लाइब्रेरी",
            liveRoomsTitle = "Ytok लाइभ",
            liveLocked = "लाइभ बन्द छ",
            walletTitle = "Ytok वालेट",
            withdrawLabel = "निकासी गर्नुहोस्",
            buyCoinsLabel = "क्वाइन किन्नुहोस्",
            totalEarnings = "कुल कमाइ",
            pendingLabel = "पेन्डिङ",
            videoIncome = "भिडियो कमाइ",
            giftIncome = "गिफ्ट कमाइ",
            creatorStudio = "क्रिएटर स्टुडियो",
            followersLabel = "फलोअर्स",
            followingLabel = "फलोइङ",
            likesLabel = "लाइक",
            languageSection = "भाषा र अनुवाद",
            countrySection = "देश, मुद्रा र समय क्षेत्र",
            appearanceSection = "स्क्रिन थिम",
            privacySection = "गोपनीयता र सुरक्षा",
            exportData = "मेरो डेटा डाउनलोड (JSON)",
            deleteAccountData = "खाता डेटा मेटाउनुहोस्",
        )
        "HI" -> YtokStrings(
            navHome = "होम",
            navDiscover = "खोजें",
            navCreate = "बनाएं",
            navLive = "लाइव",
            navProfile = "प्रोफ़ाइल",
            tabTrending = "ट्रेंडिंग",
            tabFollowing = "फ़ॉलोइंग",
            tabForYou = "आपके लिए",
            searchPlaceholder = "वीडियो, क्रिएटर, संगीत या हैशटैग खोजें",
            goLive = "लाइव जाएं",
            follow = "फ़ॉलो",
            following = "फ़ॉलोइंग",
            wallet = "वॉलेट",
            monetization = "मोनेटाइज़ेशन",
            settings = "सेटिंग्स",
            messages = "संदेश",
            notifications = "सूचनाएं",
            adminPanel = "एडमिन",
            editProfile = "प्रोफ़ाइल संपादित करें",
            publishPost = "प्रकाशित करें",
            saveDraft = "ड्राफ्ट सेव",
            signInGoogle = "Google से साइन इन करें",
            signInPhone = "नेपाल फ़ोन (+977)",
            phoneLoginTitle = "नेपाली मोबाइल नंबर",
            phonePlaceholder = "98XXXXXXXX या 97XXXXXXXX",
            sendOtp = "OTP भेजें",
            otpTitle = "6 अंकों का OTP कोड",
            verifyOtp = "सत्यापित करें और लॉगिन करें",
            resendOtp = "फिर भेजें",
            changeNumber = "नंबर बदलें",
            authNoticePhone = "SMS OTP Firebase Phone Auth द्वारा भेजा जाता है। Firebase Console में Phone और Nepal (+977) SMS चालू होना चाहिए।",
            signOut = "लॉग आउट",
            verifiedApply = "ब्लू टिक आवेदन",
            withdrawRequest = "निकासी अनुरोध",
            musicLibrary = "म्यूज़िक लाइब्रेरी",
            liveRoomsTitle = "Ytok लाइव",
            liveLocked = "लाइव लॉक है",
            walletTitle = "Ytok वॉलेट",
            withdrawLabel = "निकासी",
            buyCoinsLabel = "कॉइन खरीदें",
            totalEarnings = "कुल कमाई",
            pendingLabel = "पेंडिंग",
            videoIncome = "वीडियो आय",
            giftIncome = "गिफ्ट आय",
            creatorStudio = "क्रिएटर स्टूडियो",
            followersLabel = "फ़ॉलोअर्स",
            followingLabel = "फ़ॉलोइंग",
            likesLabel = "लाइक्स",
            languageSection = "भाषा और अनुवाद",
            countrySection = "देश, मुद्रा और समय क्षेत्र",
            appearanceSection = "स्क्रीन थीम",
            privacySection = "गोपनीयता और सुरक्षा",
            exportData = "मेरा डेटा डाउनलोड करें (JSON)",
            deleteAccountData = "खाता डेटा हटाएं",
        )
        else -> YtokStrings(
            navHome = "Home",
            navDiscover = "Discover",
            navCreate = "Create",
            navLive = "LIVE",
            navProfile = "Profile",
            tabTrending = "Trending",
            tabFollowing = "Following",
            tabForYou = "For You",
            searchPlaceholder = "Search videos, creators, sounds, #tags",
            goLive = "Go LIVE",
            follow = "Follow",
            following = "Following",
            wallet = "Wallet",
            monetization = "Monetization",
            settings = "Settings",
            messages = "Messages",
            notifications = "Alerts",
            adminPanel = "Admin",
            editProfile = "Edit Profile",
            publishPost = "Publish",
            saveDraft = "Save Draft",
            signInGoogle = "Continue with Google",
            signInPhone = "Nepal Phone (+977)",
            phoneLoginTitle = "Nepali Mobile Number",
            phonePlaceholder = "98XXXXXXXX or 97XXXXXXXX",
            sendOtp = "Send OTP Code",
            otpTitle = "6-Digit OTP Code",
            verifyOtp = "Verify & Sign In",
            resendOtp = "Resend OTP",
            changeNumber = "Change number",
            authNoticePhone = "Uses Firebase Phone Auth SMS OTP. Make sure Phone Sign-In and Nepal (+977) SMS are enabled in your Firebase Console.",
            signOut = "Sign Out",
            verifiedApply = "Blue Tick",
            withdrawRequest = "Request Payout",
            musicLibrary = "Music Library",
            liveRoomsTitle = "Ytok LIVE",
            liveLocked = "LIVE Locked",
            walletTitle = "Ytok Wallet",
            withdrawLabel = "Withdraw",
            buyCoinsLabel = "Buy Coins",
            totalEarnings = "Total Earnings",
            pendingLabel = "Pending",
            videoIncome = "Video Income",
            giftIncome = "Gift Income",
            creatorStudio = "Creator Studio",
            followersLabel = "Followers",
            followingLabel = "Following",
            likesLabel = "Likes",
            languageSection = "Language & Translation",
            countrySection = "Country, Currency & Time-Zone",
            appearanceSection = "Screen Appearance",
            privacySection = "Account Privacy & Security",
            exportData = "Download My Data (JSON)",
            deleteAccountData = "Delete Account Data",
        )
    }
}
