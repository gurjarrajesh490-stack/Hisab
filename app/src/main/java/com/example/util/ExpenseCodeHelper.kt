package com.example.util

/**
 * Maps truck expense items to 1-based numeric codes (1..30+) and localized Indian-language labels
 * so low-literacy drivers can simply type "1" for Diesel, "2" for Tyre, "16" for Loading,
 * "17" for Unloading, "25" for Insurance, "26" for EMI, "27" for Permit, etc., and always see
 * clear labels like "(1) डीजल", "(2) टायर", "(16) लोडिंग", "(17) अनलोडिंग".
 */
object ExpenseCodeHelper {

    fun localizedName(canonicalName: String, language: AppLanguage): String {
        val key = canonicalName.trim()
        if (language == AppLanguage.EN) return englishDisplayName(key)

        return when (key) {
            "Diesel" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "डीजल"
                AppLanguage.PA -> "ਡੀਜ਼ਲ"
                AppLanguage.GU -> "ડીઝલ"
                AppLanguage.MR -> "डिझेल"
                AppLanguage.BN -> "ডিজেল"
                AppLanguage.TA -> "டீசல்"
                AppLanguage.TE -> "డీజిల్"
                AppLanguage.KN -> "ಡೀಸೆಲ್"
                AppLanguage.ML -> "ഡീസൽ"
                AppLanguage.OR -> "ଡିଜେଲ୍"
                else -> key
            }

            "Tyre" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "टायर"
                AppLanguage.PA -> "ਟਾਇਰ"
                AppLanguage.GU -> "ટાયર"
                AppLanguage.MR -> "टायर"
                AppLanguage.BN -> "টায়ার"
                AppLanguage.TA -> "டயர்"
                AppLanguage.TE -> "టైర్"
                AppLanguage.KN -> "ಟೈರ್"
                AppLanguage.ML -> "ടയർ"
                AppLanguage.OR -> "ଟାୟାର"
                else -> key
            }

            "Puncture" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "पंक्चर"
                AppLanguage.PA -> "ਪੰਕਚਰ"
                AppLanguage.GU -> "પંચર"
                AppLanguage.MR -> "पंक्चर"
                AppLanguage.BN -> "পাংচার"
                AppLanguage.TA -> "பஞ்சர்"
                AppLanguage.TE -> "పంక్చర్"
                AppLanguage.KN -> "ಪಂಚರ್"
                AppLanguage.ML -> "പഞ്ചർ"
                AppLanguage.OR -> "ପଙ୍କଚର"
                else -> key
            }

            "Toll" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "टोल"
                AppLanguage.PA -> "ਟੋਲ"
                AppLanguage.GU -> "ટોલ"
                AppLanguage.MR -> "टोल"
                AppLanguage.BN -> "টোল"
                AppLanguage.TA -> "டோல்"
                AppLanguage.TE -> "టోల్"
                AppLanguage.KN -> "ಟೋಲ್"
                AppLanguage.ML -> "ടോൾ"
                AppLanguage.OR -> "ଟୋଲ୍"
                else -> key
            }

            "FASTag" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "फास्टैग"
                AppLanguage.PA -> "ਫਾਸਟੈਗ"
                AppLanguage.GU -> "ફાસ્ટેગ"
                AppLanguage.MR -> "फास्टॅग"
                AppLanguage.BN -> "ফাস্ট্যাগ"
                AppLanguage.TA -> "பாஸ்டேக்"
                AppLanguage.TE -> "ఫాస్టాగ్"
                AppLanguage.KN -> "ಫಾಸ್ಟ್‌ಟ್ಯಾಗ್"
                AppLanguage.ML -> "ഫാസ്ടാഗ്"
                AppLanguage.OR -> "ଫାଷ୍ଟ୍ୟାଗ୍"
                else -> key
            }

            "Driver Bhatta" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "ड्राइवर भत्ता"
                AppLanguage.PA -> "ਡਰਾਈਵਰ ਭੱਤਾ"
                AppLanguage.GU -> "ડ્રાઇવર ભથ્થું"
                AppLanguage.MR -> "ड्रायव्हर भत्ता"
                AppLanguage.BN -> "ড্রাইভার ভাতা"
                AppLanguage.TA -> "டிரைவர் பேட்டா"
                AppLanguage.TE -> "డ్రైవర్ బత్తా"
                AppLanguage.KN -> "ಡ್ರೈವರ್ ಭತ್ಯೆ"
                AppLanguage.ML -> "ഡ്രൈവർ ബത്ത"
                AppLanguage.OR -> "ଡ୍ରାଇଭର ଭତ୍ତା"
                else -> key
            }

            "Khuraki" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "खुराकी"
                AppLanguage.PA -> "ਖੁਰਾਕੀ"
                AppLanguage.GU -> "ખોરાકી"
                AppLanguage.MR -> "खाणावळ"
                AppLanguage.BN -> "খোরাকি"
                AppLanguage.TA -> "உணவு செலவு"
                AppLanguage.TE -> "భోజనం ఖర్చు"
                AppLanguage.KN -> "ಊಟದ ಖರ್ಚು"
                AppLanguage.ML -> "ഭക്ഷണ ചെലവ്"
                AppLanguage.OR -> "ଖୋରାକି"
                else -> key
            }

            "Driver Salary" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "ड्राइवर सैलरी"
                AppLanguage.PA -> "ਡਰਾਈਵਰ ਤਨਖਾਹ"
                AppLanguage.GU -> "ડ્રાઇવર પગાર"
                AppLanguage.MR -> "ड्रायव्हर पगार"
                AppLanguage.BN -> "ড্রাইভার বেতন"
                AppLanguage.TA -> "டிரைவர் சம்பளம்"
                AppLanguage.TE -> "డ్రైవర్ జీతం"
                AppLanguage.KN -> "ಡ್ರೈವರ್ ಸಂಬಳ"
                AppLanguage.ML -> "ഡ്രൈവർ ശമ്പളം"
                AppLanguage.OR -> "ଡ୍ରାଇଭର ଦରମା"
                else -> key
            }

            "Cleaner Salary" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "क्लीनर सैलरी"
                AppLanguage.PA -> "ਕਲੀਨਰ ਤਨਖਾਹ"
                AppLanguage.GU -> "ક્લીનર પગાર"
                AppLanguage.MR -> "क्लिनर पगार"
                AppLanguage.BN -> "ক্লিনার বেতন"
                AppLanguage.TA -> "கிளீனர் சம்பளம்"
                AppLanguage.TE -> "క్లీనర్ జీతం"
                AppLanguage.KN -> "ಕ್ಲೀನರ್ ಸಂಬಳ"
                AppLanguage.ML -> "ക്ലീനർ ശമ്പളം"
                AppLanguage.OR -> "କ୍ଲିନର ଦରମା"
                else -> key
            }

            "Urea DEF" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "यूरिया (DEF)"
                AppLanguage.PA -> "ਯੂਰੀਆ (DEF)"
                AppLanguage.GU -> "યુરિયા (DEF)"
                AppLanguage.MR -> "युरिया (DEF)"
                AppLanguage.BN -> "ইউরিয়া (DEF)"
                AppLanguage.TA -> "யூரியா (DEF)"
                AppLanguage.TE -> "యూరియా (DEF)"
                AppLanguage.KN -> "ಯೂರಿಯಾ (DEF)"
                AppLanguage.ML -> "യൂറിയ (DEF)"
                AppLanguage.OR -> "ୟୁରିଆ (DEF)"
                else -> key
            }

            "Engine Oil" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "इंजन ऑयल"
                AppLanguage.PA -> "ਇੰਜਣ ਆਇਲ"
                AppLanguage.GU -> "એન્જિન ઓઇલ"
                AppLanguage.MR -> "इंजिन ऑईल"
                AppLanguage.BN -> "ইঞ্জিন অয়েল"
                AppLanguage.TA -> "இன்ஜின் ஆயில்"
                AppLanguage.TE -> "ఇంజిన్ ఆయిల్"
                AppLanguage.KN -> "ಎಂಜಿನ್ ಆಯಿಲ್"
                AppLanguage.ML -> "എഞ്ചിൻ ഓയിൽ"
                AppLanguage.OR -> "ଇଞ୍ଜିନ ଅଏଲ୍"
                else -> key
            }

            "Grease" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "ग्रीस"
                AppLanguage.PA -> "ਗਰੀਸ"
                AppLanguage.GU -> "ગ્રીસ"
                AppLanguage.MR -> "ग्रीस"
                AppLanguage.BN -> "গ্রীস"
                AppLanguage.TA -> "கிரீஸ்"
                AppLanguage.TE -> "గ్రీజ్"
                AppLanguage.KN -> "ಗ್ರೀಸ್"
                AppLanguage.ML -> "ഗ്രീസ്"
                AppLanguage.OR -> "ଗ୍ରୀସ୍"
                else -> key
            }

            "Repair" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "रिपेयर / मिस्त्री"
                AppLanguage.PA -> "ਰਿਪੇਅਰ / ਮਿਸਤਰੀ"
                AppLanguage.GU -> "રિપેર / મિસ્ત્રી"
                AppLanguage.MR -> "दुरुस्ती / मिस्त्री"
                AppLanguage.BN -> "মেরামত / মিস্ত্রি"
                AppLanguage.TA -> "பழுது / மெக்கானிக்"
                AppLanguage.TE -> "రిపేర్ / మెకానిక్"
                AppLanguage.KN -> "ರಿಪೇರಿ / ಮೆಕ್ಯಾನಿಕ್"
                AppLanguage.ML -> "റിപ്പയർ / മെക്കാനിക്"
                AppLanguage.OR -> "ମରାମତି / ମିସ୍ତ୍ରୀ"
                else -> key
            }

            "Spare Parts" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "स्पेयर पार्ट्स"
                AppLanguage.PA -> "ਸਪੇਅਰ ਪਾਰਟਸ"
                AppLanguage.GU -> "સ્પેર પાર્ટ્સ"
                AppLanguage.MR -> "स्पेअर पार्ट्स"
                AppLanguage.BN -> "স্পেয়ার পার্টস"
                AppLanguage.TA -> "உதிரி பாகங்கள்"
                AppLanguage.TE -> "స్పేర్ పార్ట్స్"
                AppLanguage.KN -> "ಸ್ಪೇರ್ ಪಾರ್ಟ್ಸ್"
                AppLanguage.ML -> "സ്പെയർ പാർട്സ്"
                AppLanguage.OR -> "ସ୍ପେୟାର ପାର୍ଟସ୍"
                else -> key
            }

            "Battery" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "बैटरी"
                AppLanguage.PA -> "ਬੈਟਰੀ"
                AppLanguage.GU -> "બેટરી"
                AppLanguage.MR -> "बॅटरी"
                AppLanguage.BN -> "ব্যাটারি"
                AppLanguage.TA -> "பேட்டரி"
                AppLanguage.TE -> "బ్యాటరీ"
                AppLanguage.KN -> "ಬ್ಯಾಟರಿ"
                AppLanguage.ML -> "ബാറ്ററി"
                AppLanguage.OR -> "ବ୍ୟାଟେରୀ"
                else -> key
            }

            "Loading" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "लोडिंग"
                AppLanguage.PA -> "ਲੋਡਿੰਗ"
                AppLanguage.GU -> "લોડિંગ"
                AppLanguage.MR -> "लोडिंग"
                AppLanguage.BN -> "লোডিং"
                AppLanguage.TA -> "ஏற்று கூலி"
                AppLanguage.TE -> "లోడింగ్"
                AppLanguage.KN -> "ಲೋಡಿಂಗ್"
                AppLanguage.ML -> "ലോഡിംഗ്"
                AppLanguage.OR -> "ଲୋଡିଂ"
                else -> key
            }

            "Unloading" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "अनलोडिंग"
                AppLanguage.PA -> "ਅਨਲੋਡਿੰਗ"
                AppLanguage.GU -> "અનલોડિંગ"
                AppLanguage.MR -> "अनलोडिंग"
                AppLanguage.BN -> "আনলোডিং"
                AppLanguage.TA -> "இறக்கு கூலி"
                AppLanguage.TE -> "అన్‌లోడింగ్"
                AppLanguage.KN -> "ಅನ್‌ಲೋಡಿಂಗ್"
                AppLanguage.ML -> "അൺലോഡിംഗ്"
                AppLanguage.OR -> "ଅନଲୋଡିଂ"
                else -> key
            }

            "Kanta" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "कांटा (तौल)"
                AppLanguage.PA -> "ਕੰਡਾ (ਤੋਲ)"
                AppLanguage.GU -> "કાંટો (તોલ)"
                AppLanguage.MR -> "काटा (वजन)"
                AppLanguage.BN -> "কাঁটা (ওজন)"
                AppLanguage.TA -> "எடை (கான்டா)"
                AppLanguage.TE -> "కాంటా (తూకం)"
                AppLanguage.KN -> "ತೂಕ (ಕಾಂಟಾ)"
                AppLanguage.ML -> "തൂക്കം (കാണ്ട)"
                AppLanguage.OR -> "କଣ୍ଟା (ଓଜନ)"
                else -> key
            }

            "Chai Pani" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "चाय-पानी"
                AppLanguage.PA -> "ਚਾਹ-ਪਾਣੀ"
                AppLanguage.GU -> "ચા-પાણી"
                AppLanguage.MR -> "चहा-पाणी"
                AppLanguage.BN -> "চা-পানি"
                AppLanguage.TA -> "டீ / தண்ணீர்"
                AppLanguage.TE -> "టీ / నీళ్ళు"
                AppLanguage.KN -> "ಚಹಾ / ನೀರು"
                AppLanguage.ML -> "ചായ / വെള്ളം"
                AppLanguage.OR -> "ଚା-ପାଣି"
                else -> key
            }

            "Parking" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "पार्किंग"
                AppLanguage.PA -> "ਪਾਰਕਿੰਗ"
                AppLanguage.GU -> "પાર્કિંગ"
                AppLanguage.MR -> "पार्किंग"
                AppLanguage.BN -> "পার্কিং"
                AppLanguage.TA -> "பார்க்கிங்"
                AppLanguage.TE -> "పార్కింగ్"
                AppLanguage.KN -> "ಪಾರ್ಕಿಂಗ್"
                AppLanguage.ML -> "പാർക്കിംഗ്"
                AppLanguage.OR -> "ପାର୍କିଂ"
                else -> key
            }

            "Washing" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "धुलाई"
                AppLanguage.PA -> "ਧੁਆਈ"
                AppLanguage.GU -> "ધુલાઈ"
                AppLanguage.MR -> "धुलाई"
                AppLanguage.BN -> "ধোলাই"
                AppLanguage.TA -> "கழுவுதல்"
                AppLanguage.TE -> "వాషింగ్"
                AppLanguage.KN -> "ತೊಳೆಯುವಿಕೆ"
                AppLanguage.ML -> "വാഷിംഗ്"
                AppLanguage.OR -> "ଧୁଆଧୁଇ"
                else -> key
            }

            "Police" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "पुलिस"
                AppLanguage.PA -> "ਪੁਲਿਸ"
                AppLanguage.GU -> "પોલીસ"
                AppLanguage.MR -> "पोलीस"
                AppLanguage.BN -> "পুলিশ"
                AppLanguage.TA -> "போலீஸ்"
                AppLanguage.TE -> "పోలీస్"
                AppLanguage.KN -> "ಪೊಲೀಸ್"
                AppLanguage.ML -> "പോലീസ്"
                AppLanguage.OR -> "ପୋଲିସ୍"
                else -> key
            }

            "RTO" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "RTO"
                AppLanguage.PA -> "RTO"
                AppLanguage.GU -> "RTO"
                AppLanguage.MR -> "RTO"
                AppLanguage.BN -> "RTO"
                AppLanguage.TA -> "RTO"
                AppLanguage.TE -> "RTO"
                AppLanguage.KN -> "RTO"
                AppLanguage.ML -> "RTO"
                AppLanguage.OR -> "RTO"
                else -> key
            }

            "Challan" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "चालान"
                AppLanguage.PA -> "ਚਲਾਨ"
                AppLanguage.GU -> "ચલણ"
                AppLanguage.MR -> "चलन"
                AppLanguage.BN -> "চালান"
                AppLanguage.TA -> "அபராதம்"
                AppLanguage.TE -> "చలాన్"
                AppLanguage.KN -> "ಚಲನ್"
                AppLanguage.ML -> "ചലാൻ"
                AppLanguage.OR -> "ଚାଲାଣ"
                else -> key
            }

            "Insurance" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "बीमा"
                AppLanguage.PA -> "ਬੀਮਾ"
                AppLanguage.GU -> "વીમો"
                AppLanguage.MR -> "विमा"
                AppLanguage.BN -> "বীমা"
                AppLanguage.TA -> "காப்பீடு"
                AppLanguage.TE -> "బీమా"
                AppLanguage.KN -> "ವಿಮೆ"
                AppLanguage.ML -> "ഇൻഷുറൻസ്"
                AppLanguage.OR -> "ବୀମା"
                else -> key
            }

            "EMI" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "किस्त (EMI)"
                AppLanguage.PA -> "ਕਿਸ਼ਤ (EMI)"
                AppLanguage.GU -> "હપ્તો (EMI)"
                AppLanguage.MR -> "हप्ता (EMI)"
                AppLanguage.BN -> "কিস্তি (EMI)"
                AppLanguage.TA -> "EMI தவணை"
                AppLanguage.TE -> "EMI వాయిదా"
                AppLanguage.KN -> "EMI ಕಂತು"
                AppLanguage.ML -> "EMI തവണ"
                AppLanguage.OR -> "କିସ୍ତି (EMI)"
                else -> key
            }

            "Permit" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "परमिट"
                AppLanguage.PA -> "ਪਰਮਿਟ"
                AppLanguage.GU -> "પરમિટ"
                AppLanguage.MR -> "परमिट"
                AppLanguage.BN -> "পারমিট"
                AppLanguage.TA -> "பெர்மிட்"
                AppLanguage.TE -> "పర్మిట్"
                AppLanguage.KN -> "ಪರ್ಮಿಟ್"
                AppLanguage.ML -> "പെർമിറ്റ്"
                AppLanguage.OR -> "ପରମିଟ୍"
                else -> key
            }

            "Road Tax" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "रोड टैक्स"
                AppLanguage.PA -> "ਰੋਡ ਟੈਕਸ"
                AppLanguage.GU -> "રોડ ટેક્સ"
                AppLanguage.MR -> "रोड टॅक्स"
                AppLanguage.BN -> "রোড ট্যাক্স"
                AppLanguage.TA -> "சாலை வரி"
                AppLanguage.TE -> "రోడ్ టాక్స్"
                AppLanguage.KN -> "ರೋಡ್ ಟ್ಯಾಕ್ಸ್"
                AppLanguage.ML -> "റോഡ് ടാക്സ്"
                AppLanguage.OR -> "ରୋଡ୍ ଟ୍ୟାକ୍ସ"
                else -> key
            }

            "Fitness" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "फिटनेस"
                AppLanguage.PA -> "ਫਿਟਨੈਸ"
                AppLanguage.GU -> "ફિટનેસ"
                AppLanguage.MR -> "फिटनेस"
                AppLanguage.BN -> "ফিটনেস"
                AppLanguage.TA -> "பிட்னஸ்"
                AppLanguage.TE -> "ఫిట్‌నెస్"
                AppLanguage.KN -> "ಫಿಟ್ನೆಸ್"
                AppLanguage.ML -> "ഫിറ്റ്നസ്"
                AppLanguage.OR -> "ଫିଟନେସ୍"
                else -> key
            }

            "Broker Commission" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "ब्रोकर कमीशन"
                AppLanguage.PA -> "ਬਰੋਕਰ ਕਮਿਸ਼ਨ"
                AppLanguage.GU -> "બ્રોકર કમિશન"
                AppLanguage.MR -> "ब्रोकर कमिशन"
                AppLanguage.BN -> "ব্রোকার কমিশন"
                AppLanguage.TA -> "புரோக்கர் கமிஷன்"
                AppLanguage.TE -> "బ్రోకర్ కమిషన్"
                AppLanguage.KN -> "ಬ್ರೋಕರ್ ಕಮಿಷನ್"
                AppLanguage.ML -> "ബ്രോക്കർ കമ്മീഷൻ"
                AppLanguage.OR -> "ବ୍ରୋକର କମିଶନ"
                else -> key
            }

            // Legacy combined names kept for historical Firestore entries
            "Tyre/Puncture" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "टायर / पंक्चर"
                AppLanguage.PA -> "ਟਾਇਰ / ਪੰਕਚਰ"
                AppLanguage.GU -> "ટાયર / પંચર"
                AppLanguage.MR -> "टायर / पंक्चर"
                AppLanguage.BN -> "টায়ার / পাংচার"
                AppLanguage.TA -> "டயர் / பஞ்சர்"
                AppLanguage.TE -> "టైర్ / పంక్చర్"
                AppLanguage.KN -> "ಟೈರ್ / ಪಂಚರ್"
                AppLanguage.ML -> "ടയർ / പഞ്ചർ"
                AppLanguage.OR -> "ଟାୟାର / ପଙ୍କଚର"
                else -> key
            }

            "Toll/FASTag" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "टोल / फास्टैग"
                AppLanguage.PA -> "ਟੋਲ / ਫਾਸਟੈਗ"
                AppLanguage.GU -> "ટોલ / ફાસ્ટેગ"
                AppLanguage.MR -> "टोल / फास्टॅग"
                AppLanguage.BN -> "টোল / ফাস্ট্যাগ"
                AppLanguage.TA -> "டோல் / பாஸ்டேக்"
                AppLanguage.TE -> "టోల్ / ఫాస్టాగ్"
                AppLanguage.KN -> "ಟೋಲ್ / ಫಾಸ್ಟ್‌ಟ್ಯಾಗ್"
                AppLanguage.ML -> "ടോൾ / ഫാസ്ടാഗ്"
                AppLanguage.OR -> "ଟୋଲ୍ / ଫାଷ୍ଟ୍ୟାଗ୍"
                else -> key
            }

            "Driver Bhatta/Khuraki" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "ड्राइवर भत्ता / खुराकी"
                AppLanguage.PA -> "ਡਰਾਈਵਰ ਭੱਤਾ / ਖੁਰਾਕੀ"
                AppLanguage.GU -> "ડ્રાઇવર ભથ્થું / ખોરાકી"
                AppLanguage.MR -> "ड्रायव्हर भत्ता / खाणावळ"
                AppLanguage.BN -> "ড্রাইভার ভাতা / খোরাকি"
                AppLanguage.TA -> "டிரைவர் பேட்டா"
                AppLanguage.TE -> "డ్రైవర్ బత్తా"
                AppLanguage.KN -> "ಡ್ರೈವರ್ ಭತ್ಯೆ"
                AppLanguage.ML -> "ഡ്രൈവർ ബത്ത"
                AppLanguage.OR -> "ଡ୍ରାଇଭର ଭତ୍ତା / ଖୋରାକି"
                else -> key
            }

            "Repair/Service" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "रिपेयर / मिस्त्री"
                AppLanguage.PA -> "ਰਿਪੇਅਰ / ਮਿਸਤਰੀ"
                AppLanguage.GU -> "રિપેર / સર્વિસ"
                AppLanguage.MR -> "दुरुस्ती / सर्व्हिस"
                AppLanguage.BN -> "মেরামত / সার্ভিস"
                AppLanguage.TA -> "பழுது / சர்வீஸ்"
                AppLanguage.TE -> "రిపేర్ / సర్వీస్"
                AppLanguage.KN -> "ರಿಪೇರಿ / ಸರ್ವೀಸ್"
                AppLanguage.ML -> "റിപ്പയർ / സർവീസ്"
                AppLanguage.OR -> "ମରାମତି / ସର୍ଭିସ୍"
                else -> key
            }

            "Loading/Unloading" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "लोडिंग / अनलोडिंग"
                AppLanguage.PA -> "ਲੋਡਿੰਗ / ਅਨਲੋਡਿੰਗ"
                AppLanguage.GU -> "લોડિંગ / અનલોડિંગ"
                AppLanguage.MR -> "लोडिंग / अनलोडिंग"
                AppLanguage.BN -> "লোডিং / আনলোডিং"
                AppLanguage.TA -> "ஏற்று / இறக்கு கூலி"
                AppLanguage.TE -> "లోడింగ్ / అన్‌లోడింగ్"
                AppLanguage.KN -> "ಲೋಡಿಂಗ್ / ಅನ್‌ಲೋಡಿಂಗ್"
                AppLanguage.ML -> "ലോഡിംഗ് / അൺലോഡിംഗ്"
                AppLanguage.OR -> "ଲୋଡିଂ / ଅନଲୋଡିଂ"
                else -> key
            }

            "Police/RTO/Challan" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "पुलिस / RTO / चालान"
                AppLanguage.PA -> "ਪੁਲਿਸ / RTO / ਚਲਾਨ"
                AppLanguage.GU -> "પોલીસ / RTO / ચલણ"
                AppLanguage.MR -> "पोलीस / RTO / चलन"
                AppLanguage.BN -> "পুলিশ / RTO / চালান"
                AppLanguage.TA -> "போலீஸ் / RTO / அபராதம்"
                AppLanguage.TE -> "పోలీస్ / RTO / చలాన్"
                AppLanguage.KN -> "ಪೊಲೀಸ್ / RTO / ಚಲನ್"
                AppLanguage.ML -> "പോലീസ് / RTO / ചലാൻ"
                AppLanguage.OR -> "ପୋଲିସ୍ / RTO / ଚାଲାଣ"
                else -> key
            }

            "Insurance/EMI/Permit" -> when (language) {
                AppLanguage.HI, AppLanguage.RAJ -> "बीमा / किस्त / परमिट"
                AppLanguage.PA -> "ਬੀਮਾ / ਕਿਸ਼ਤ / ਪਰਮਿਟ"
                AppLanguage.GU -> "વીમો / હપ્તો / પરમિટ"
                AppLanguage.MR -> "विमा / हप्ता / परमिट"
                AppLanguage.BN -> "বীমা / কিস্তি / পারমিট"
                AppLanguage.TA -> "காப்பீடு / EMI / பெர்மிட்"
                AppLanguage.TE -> "బీమా / EMI / పర్మిట్"
                AppLanguage.KN -> "ವಿಮೆ / EMI / ಪರ್ಮಿಟ್"
                AppLanguage.ML -> "ഇൻഷുറൻസ് / EMI / പെർമിറ്റ്"
                AppLanguage.OR -> "ବୀମା / କିସ୍ତି / ପରମିଟ୍"
                else -> key
            }

            else -> key
        }
    }

    private fun englishDisplayName(key: String): String = when (key) {
        "Urea DEF" -> "Urea (DEF)"
        "Kanta" -> "Weighbridge (Kanta)"
        "Chai Pani" -> "Chai / Pani"
        else -> key
    }

    /** Formats as "(1) डीजल", "(2) टायर", "(16) लोडिंग", "(17) अनलोडिंग", etc. */
    fun formatCodedLabel(code: Int, canonicalName: String, language: AppLanguage): String {
        return "($code) ${localizedName(canonicalName, language)}"
    }

    fun codeForExpense(canonicalName: String, expenseItems: List<String>): Int? {
        val idx = expenseItems.indexOfFirst { it.equals(canonicalName.trim(), ignoreCase = true) }
        return if (idx >= 0) idx + 1 else null
    }

    fun formatExpenseWithCode(
        canonicalName: String,
        expenseItems: List<String>,
        language: AppLanguage
    ): String {
        val code = codeForExpense(canonicalName, expenseItems)
        val localized = localizedName(canonicalName, language)
        return if (code != null) "($code) $localized" else localized
    }

    /**
     * Parses both ASCII digits ("1", "25") and Indic digits ("१", "२५", "੧", "૧", etc.)
     * into a matching (code, canonicalName) pair.
     */
    fun findByCode(rawInput: String, expenseItems: List<String>): Pair<Int, String>? {
        val normalized = normalizeDigits(rawInput)
        val code = normalized.toIntOrNull() ?: return null
        val index = code - 1
        return if (index in expenseItems.indices) {
            code to expenseItems[index]
        } else {
            null
        }
    }

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder()
        for (ch in input) {
            if (ch.isDigit()) {
                val numeric = Character.getNumericValue(ch)
                if (numeric in 0..9) sb.append(numeric)
            }
        }
        return sb.toString()
    }
}
