package com.example.ui.legal

import com.example.data.model.AppLanguage

object LegalPolicies {
  const val TERMS_VERSION = "1.0"
  const val PRIVACY_POLICY_VERSION = "1.0"
  const val EFFECTIVE_DATE_EN = "23 December 2026"
  const val EFFECTIVE_DATE_HI = "23 दिसंबर 2026"
  const val GRIEVANCE_EMAIL = "laxmirasoi56@gmail.com"
  const val OPERATOR_NAME_EN = "DesiRide, Madhubani, Bihar, India"
  const val OPERATOR_NAME_HI = "DesiRide, मधुबनी, बिहार, भारत"
  const val GRIEVANCE_OFFICER_EN = "DesiRide Grievance Desk"
  const val GRIEVANCE_OFFICER_HI = "DesiRide शिकायत निवारण डेस्क"

  // Exact verbatim mandatory consent copy required for registration & driver KYC
  const val CONSENT_TEXT_EN =
    "I have read and agree to DesiRide's Terms & Conditions and Privacy Policy, including the collection and use of my personal information as described in the Privacy Policy."
  const val TERMS_LINK_EN = "Terms & Conditions"
  const val PRIVACY_LINK_EN = "Privacy Policy"

  const val CONSENT_TEXT_HI =
    "मैंने DesiRide की नियम एवं शर्तें और गोपनीयता नीति पढ़ ली है और मैं उनसे सहमत हूँ, जिसमें गोपनीयता नीति में वर्णित मेरी व्यक्तिगत जानकारी का संग्रह और उपयोग शामिल है।"
  const val TERMS_LINK_HI = "नियम एवं शर्तें"
  const val PRIVACY_LINK_HI = "गोपनीयता नीति"

  data class LegalSection(
    val number: String,
    val title: String,
    val body: String,
  )

  enum class LegalDocumentType {
    TERMS,
    PRIVACY,
  }

  fun termsTitle(language: AppLanguage): String =
    if (language == AppLanguage.HINDI) "नियम एवं शर्तें" else "Terms & Conditions"

  fun privacyTitle(language: AppLanguage): String =
    if (language == AppLanguage.HINDI) "गोपनीयता नीति" else "Privacy Policy"

  fun consentText(language: AppLanguage): String =
    if (language == AppLanguage.HINDI) CONSENT_TEXT_HI else CONSENT_TEXT_EN

  fun termsLinkText(language: AppLanguage): String =
    if (language == AppLanguage.HINDI) TERMS_LINK_HI else TERMS_LINK_EN

  fun privacyLinkText(language: AppLanguage): String =
    if (language == AppLanguage.HINDI) PRIVACY_LINK_HI else PRIVACY_LINK_EN

  fun termsSections(language: AppLanguage): List<LegalSection> =
    if (language == AppLanguage.HINDI) {
      listOf(
        LegalSection(
          "1",
          "प्लेटफ़ॉर्म का परिचय और भूमिका",
          "DesiRide एक स्थानीय राइड-शेयरिंग और सवारी बुकिंग प्लेटफ़ॉर्म है जो यात्रियों और सत्यापित स्थानीय वाहन चालकों को आपस में जोड़ता है। DesiRide केवल तकनीकी मध्यस्थ के रूप में कार्य करता है और स्वयं परिवहन सेवा प्रदाता नहीं है।",
        ),
        LegalSection(
          "2",
          "पात्रता और खाता सुरक्षा",
          "खाता बनाने के लिए आपकी आयु कम से कम 18 वर्ष होनी चाहिए। आप अपने Google खाते, मोबाइल नंबर, प्रोफ़ाइल जानकारी और ऐप लॉक PIN को सुरक्षित रखने के लिए स्वयं ज़िम्मेदार हैं। दूसरे व्यक्ति के खाते या नंबर का उपयोग करना सख़्त वर्जित है।",
        ),
        LegalSection(
          "3",
          "यात्री और चालक की ज़िम्मेदारियाँ",
          "यात्रियों को समय पर पिकअप स्थान पर पहुँचना होगा और चालक को अपना निजी 4-अंकीय बोर्डिंग PIN केवल सवारी शुरू करते समय बताना होगा। चालकों को वैध ड्राइविंग लाइसेंस, वाहन पंजीकरण और सत्य KYC दस्तावेज़ जमा करना तथा भारत के मोटर वाहन नियमों का पालन करना अनिवार्य है।",
        ),
        LegalSection(
          "4",
          "किराया, भुगतान और रद्दीकरण",
          "दिखाया गया किराया प्रति सीट दर और बुक की गई सीटों के आधार पर तय होता है। नकद या सीधे UPI भुगतान यात्री और चालक के बीच सीधे होते हैं। अनावश्यक या बार-बार फ़र्ज़ी बुकिंग/रद्दीकरण करने पर खाता निलंबित किया जा सकता है।",
        ),
        LegalSection(
          "5",
          "स्वीकार्य उपयोग और सुरक्षा",
          "किसी भी प्रकार के उत्पीड़न, धोखाधड़ी, अवैध गतिविधि, सिस्टम से छेड़छाड़, या किराया/सीट डेटा बदलने का प्रयास करने पर खाता तुरंत बंद किया जा सकता है और कानूनी कार्रवाई की जा सकती है। आपात स्थिति में ऐप में दिया गया SOS विकल्प और राष्ट्रीय हेल्पलाइन 112 उपयोग करें।",
        ),
        LegalSection(
          "6",
          "दायित्व की सीमा",
          "जहाँ कानून अनुमति देता है, DesiRide स्वतंत्र चालकों या यात्रियों के आचरण, वाहन की स्थिति, मार्ग में देरी या सीधे नकद/UPI लेनदेन से होने वाले किसी भी अप्रत्यक्ष नुकसान के लिए उत्तरदायी नहीं है।",
        ),
        LegalSection(
          "7",
          "कानून, अपडेट और शिकायत निवारण",
          "ये नियम भारत के कानूनों (सूचना प्रौद्योगिकी अधिनियम, 2000 सहित) के अधीन हैं। संचालक: $OPERATOR_NAME_HI। नियमों में किसी भी बदलाव की सूचना नए संस्करण संख्या के साथ दी जाएगी। किसी भी शिकायत या प्रश्न के लिए ईमेल करें: $GRIEVANCE_EMAIL",
        ),
      )
    } else {
      listOf(
        LegalSection(
          "1",
          "Acceptance & Platform Role",
          "DesiRide is a local ride-sharing and seat-booking platform that connects passengers with local vehicle drivers across India. DesiRide operates solely as a technology intermediary and is not itself a transport carrier or employer of drivers.",
        ),
        LegalSection(
          "2",
          "Eligibility & Account Security",
          "You must be at least 18 years old and legally capable of entering into a contract under Indian law to register. You are responsible for maintaining the confidentiality of your Google sign-in session, mobile number, profile details, and 4-digit unlock PIN. You may not register using another person's identity or phone number.",
        ),
        LegalSection(
          "3",
          "Passenger & Driver Responsibilities",
          "Passengers must arrive at the chosen pickup point on time and share their private 4-digit boarding PIN with the assigned driver only at pickup. Drivers must hold valid driving licences, vehicle documents, and insurance, submit truthful KYC records, follow the Motor Vehicles Act, and treat passengers respectfully.",
        ),
        LegalSection(
          "4",
          "Fares, Payments & Cancellations",
          "Displayed trip fares are calculated from the published per-seat fare and seats booked. Cash or direct UPI payments are settled directly between passenger and driver. Fake bookings, fare tampering, or repeated abusive cancellations may lead to temporary or permanent account suspension.",
        ),
        LegalSection(
          "5",
          "Prohibited Conduct & Safety",
          "Fraud, harassment, unlawful transport, bypassing security checks, reverse-engineering app controls, or attempting unauthorized access to other users' bookings is strictly prohibited. In an emergency, use the in-app SOS option or dial India's national emergency number 112.",
        ),
        LegalSection(
          "6",
          "Limitation of Liability",
          "To the maximum extent permitted by Indian law, DesiRide is not liable for indirect or consequential losses arising from independent driver or passenger conduct, route delays, road conditions, or off-platform cash/UPI disputes.",
        ),
        LegalSection(
          "7",
          "Governing Law, Updates & Grievance Contact",
          "These Terms are governed by the laws of India, including the Information Technology Act, 2000. Operator: $OPERATOR_NAME_EN. Material updates will carry a new version number. Grievance Officer / Support: $GRIEVANCE_EMAIL",
        ),
      )
    }

  fun privacySections(language: AppLanguage): List<LegalSection> =
    if (language == AppLanguage.HINDI) {
      listOf(
        LegalSection(
          "1",
          "हम कौन-सी जानकारी एकत्र करते हैं",
          "केवल आवश्यक सेवा जानकारी एकत्र की जाती है: Google खाता पहचान (नाम, ईमेल, UID), मोबाइल नंबर, प्रोफ़ाइल सेल्फ़ी, सवारी बुकिंग इतिहास, ऐप सूचना टोकन (FCM), और चालक KYC के लिए वाहन नंबर, लाइसेंस नंबर व दस्तावेज़ फ़ोटो। हम अनावश्यक SMS, कॉल लॉग या संपर्क सूची नहीं पढ़ते।",
        ),
        LegalSection(
          "2",
          "जानकारी का उपयोग और सहमति",
          "आपकी जानकारी का उपयोग केवल खाता सुरक्षा, सवारी मिलान, बुकिंग सूचनाएँ, चालक सत्यापन, सुरक्षा/SOS सहायता और कानूनी अनुपालन के लिए होता है। पंजीकरण सहमति के साथ कोई मार्केटिंग सहमति जोड़ी नहीं गई है। अलग अनुमति के बिना कोई प्रचार संदेश नहीं भेजा जाएगा।",
        ),
        LegalSection(
          "3",
          "लोकेशन (GPS) गोपनीयता",
          "लोकेशन का उपयोग केवल ऐप खुला होने पर पास की सवारी खोजने, पिकअप/ड्रॉप पिन चुनने और सक्रिय सवारी के दौरान लाइव ट्रैकिंग के लिए होता है। हम बैकग्राउंड लोकेशन ट्रैक नहीं करते।",
        ),
        LegalSection(
          "4",
          "जानकारी साझा करना और सुरक्षा",
          "सक्रिय बुकिंग के दौरान केवल आवश्यक विवरण (जैसे नाम और संपर्क) संबंधित यात्री और चालक को दिखाए जाते हैं। आपका 4-अंकीय बोर्डिंग PIN चालक से छुपाकर हैश रूप में सत्यापित होता है। डेटा HTTPS और Firebase सुरक्षा नियमों से सुरक्षित है।",
        ),
        LegalSection(
          "5",
          "डेटा भंडारण और हटाने का अधिकार",
          "भारत के डिजिटल व्यक्तिगत डेटा संरक्षण अधिनियम (DPDP Act, 2023) के अनुसार, आप अपनी जानकारी देखने, सुधारने या खाता व डेटा हटाने का अनुरोध $GRIEVANCE_EMAIL पर भेजकर कर सकते हैं। कानूनी/सुरक्षा ऑडिट के लिए आवश्यक सहमति रिकॉर्ड को छोड़कर आपका डेटा हटा दिया जाएगा।",
        ),
        LegalSection(
          "6",
          "शिकायत अधिकारी और संपर्क",
          "डेटा गोपनीयता या शिकायत के लिए संपर्क करें: $GRIEVANCE_OFFICER_HI, $OPERATOR_NAME_HI — ईमेल: $GRIEVANCE_EMAIL",
        ),
      )
    } else {
      listOf(
        LegalSection(
          "1",
          "Information We Collect",
          "We collect only the information needed to run DesiRide safely: Google sign-in identity (UID, name, verified email), mobile number, profile selfie, ride and booking records, notification device token (FCM), consent version and timestamp, and for driver KYC: vehicle number, licence/ID number, and verification photos. We do not read SMS messages, call logs, or your phone contacts.",
        ),
        LegalSection(
          "2",
          "How We Use Your Data (No Bundled Marketing)",
          "Personal data is used strictly to authenticate accounts, match riders and drivers, calculate fares, send transactional booking and safety notifications, verify driver KYC, prevent fraud, and meet Indian legal obligations. Marketing consent is never bundled with registration, and promotional messages will not be sent without a separate opt-in.",
        ),
        LegalSection(
          "3",
          "Location Privacy",
          "GPS location is accessed only while the app is in use—to show nearby rides, help select pickup/drop pins, and share trip progress during an active ride. DesiRide does not request background location tracking permission.",
        ),
        LegalSection(
          "4",
          "Sharing, Security & PIN Protection",
          "We do not sell your personal information. Only necessary booking details are shared between the assigned passenger and driver for a trip. Your 4-digit boarding PIN is shown only to you and verified against a cryptographic hash on the ride manifest. Network calls use HTTPS, local unlock PINs are salted and hashed with PBKDF2, and sensitive preferences are excluded from cloud backup.",
        ),
        LegalSection(
          "5",
          "Data Retention, Your Rights & Deletion",
          "Under India's Digital Personal Data Protection Act, 2023 (DPDP Act), you have the right to access, correct, or request deletion of your personal data and account. Send a deletion request from your registered email to $GRIEVANCE_EMAIL; data is deleted after verification except records required by law, safety, or immutable consent audit logs.",
        ),
        LegalSection(
          "6",
          "Grievance Officer & Contact",
          "For privacy questions or DPDP Act requests: $GRIEVANCE_OFFICER_EN, $OPERATOR_NAME_EN — Email: $GRIEVANCE_EMAIL",
        ),
      )
    }
}
