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
          "एकत्रित की जाने वाली जानकारी का दायरा और न्यूनतम संग्रहण सिद्धांत",
          "हम डेटा न्यूनतमकरण (Data Minimization) के सिद्धांत का पालन करते हैं। हम केवल वही व्यक्तिगत डेटा एकत्र करते हैं जो सेवा संचालन के लिए अत्यंत आवश्यक है: Google खाता पहचान (UID, सत्यापित ईमेल, नाम), मोबाइल नंबर, प्रोफ़ाइल सेल्फ़ी, सवारी बुकिंग और यात्रा इतिहास, डिवाइस टोकन (FCM), और चालक KYC के लिए वाहन पंजीकरण, ड्राइविंग लाइसेंस व दस्तावेज़ छवियाँ। हम आपके संपर्क (Contacts), SMS, कॉल लॉग, या डिवाइस पर मौजूद अन्य निजी फ़ाइलों तक पहुँच नहीं रखते हैं।",
        ),
        LegalSection(
          "2",
          "डेटा प्रसंस्करण के कानूनी आधार और उद्देश्य",
          "आपकी जानकारी का प्रसंस्करण निम्नलिखित कानूनी आधारों पर किया जाता है: (क) आपकी स्पष्ट और स्वैच्छिक सहमति; (ख) यात्री और चालक के बीच राइड-शेयरिंग अनुबंध को पूरा करना; (ग) भारत के कानून के तहत वैधानिक दायित्वों का पालन (जैसे IT Act 2000 और IT Intermediary Guidelines); और (घ) धोखाधड़ी निवारण और प्लेटफ़ॉर्म सुरक्षा। किसी भी प्रकार की मार्केटिंग या प्रचार सामग्री के लिए कभी भी बंडल (Bundled) सहमति नहीं ली जाती है।",
        ),
        LegalSection(
          "3",
          "लोकेशन डेटा (GPS) संरक्षण और उपयोग",
          "भौगोलिक स्थिति (GPS) डेटा का उपयोग केवल फ़ोरग्राउंड में किया जाता है जब ऐप सक्रिय रूप से खुला हो — जैसे पास के रूट खोजना, पिकअप/ड्रॉप पिन सेट करना और सक्रिय यात्रा के दौरान लाइव नेविगेशन व सुरक्षा ट्रैकिंग। DesiRide कभी भी पृष्ठभूमि (Background) में आपकी लोकेशन ट्रैक नहीं करता है। आप अपने डिवाइस की सेटिंग्स से कभी भी लोकेशन अनुमति वापस ले सकते हैं।",
        ),
        LegalSection(
          "4",
          "डेटा सुरक्षा, क्रेडेंशियल और बोर्डिंग PIN का एन्क्रिप्शन",
          "आपके सभी डेटा ट्रांसमिशन HTTPS / TLS 1.3 एन्क्रिप्शन के माध्यम से होते हैं। ऐप के भीतर स्थानीय सुरक्षा (जैसे ऐप अनलॉक PIN) को सादे पाठ में सहेजने के बजाय PBKDF2 साल्टेड हैश के रूप में सुरक्षित किया जाता है। यात्री का 4-अंकीय बोर्डिंग PIN पूरी तरह गोपनीय रहता है और केवल यात्रा सत्यापन के लिए क्रिप्टोग्राफिक रूप से संसाधित होता है। संवेदनशील प्राथमिकताएँ Google क्लाउड बैकअप से बाहर रखी जाती हैं।",
        ),
        LegalSection(
          "5",
          "भारत का डिजिटल व्यक्तिगत डेटा संरक्षण अधिनियम (DPDP Act, 2023) और आपके अधिकार",
          "भारत के DPDP Act, 2023 के तहत आपको निम्नलिखित अधिकार प्राप्त हैं: (1) जानकारी प्राप्त करने का अधिकार कि आपका कौन सा डेटा संसाधित हो रहा है; (2) डेटा को सही, अद्यतन या संशोधित करने का अधिकार; (3) अपना डेटा मिटाने और खाता बंद करने का अधिकार ('पुनःस्थापना/हटाने का अधिकार'); और (4) अपनी सहमति वापस लेने का अधिकार। आप $GRIEVANCE_EMAIL पर ईमेल भेजकर अपने अधिकारों का उपयोग कर सकते हैं।",
        ),
        LegalSection(
          "6",
          "डेटा प्रतिधारण (Retention) और साझाकरण",
          "हम आपके व्यक्तिगत डेटा को केवल तब तक अपने पास रखते हैं जब तक आपका खाता सक्रिय है या कानूनी, सुरक्षा और कर संबंधी दायित्वों को पूरा करने के लिए आवश्यक है। डेटा किसी भी तीसरे पक्ष को बेचा नहीं जाता है। केवल यात्रा समन्वय के लिए आवश्यक न्यूनतम विवरण (जैसे नाम और वाहन नंबर) संबंधित यात्री और चालक के बीच साझा किए जाते हैं।",
        ),
        LegalSection(
          "7",
          "शिकायत निवारण अधिकारी और गोपनीयता संपर्क",
          "डेटा गोपनीयता से जुड़ी किसी भी शिकायत, संदेह या DPDP Act अनुरोध के लिए हमारे नामित शिकायत अधिकारी से संपर्क करें: $GRIEVANCE_OFFICER_HI, $OPERATOR_NAME_HI — ईमेल: $GRIEVANCE_EMAIL",
        ),
      )
    } else {
      listOf(
        LegalSection(
          "1",
          "Scope of Information Collected & Data Minimization",
          "In strict adherence to the data minimization principle, DesiRide collects only the personal data strictly required to provide and secure our ride-sharing services: Google account identity (UID, verified email, display name), mobile number, profile selfie, trip booking history, device push notification tokens (FCM), and for driver KYC: vehicle plate number, driving licence details, and verification photographs. We do not access, read, or store your phone contacts, SMS messages, call logs, or media gallery files.",
        ),
        LegalSection(
          "2",
          "Lawful Basis & Explicit Consent",
          "We process your personal data based on recognized lawful grounds: (a) your explicit, granular, and affirmative consent; (b) performance of the transport contract between passenger and driver; (c) compliance with legal obligations under Indian law (including the Information Technology Act, 2000 and IT Intermediary Guidelines); and (d) legitimate interests in preventing fraud and ensuring physical safety. Marketing consent is never bundled with core registration terms; promotional opt-ins require a distinct user action.",
        ),
        LegalSection(
          "3",
          "Geolocation & Foreground-Only GPS Privacy",
          "Precise GPS location data is accessed exclusively while the application is in the foreground and actively in use—such as discovering nearby routes, setting pickup/drop pins, and monitoring active trip progress. DesiRide does not request or perform continuous background location tracking. You retain full control to revoke location permissions at any time through your device operating system settings.",
        ),
        LegalSection(
          "4",
          "Data Security, Cryptographic Hashing & PIN Privacy",
          "All network communication is protected via TLS 1.3 encrypted transport protocols. Local security credentials (such as your app unlock PIN) are never stored in plain text; they are secured using PBKDF2 key derivation with unique cryptographic salts. Your 4-digit trip boarding PIN is strictly confidential and verified via secure manifest validation. Sensitive app states are explicitly excluded from automatic cloud backups.",
        ),
        LegalSection(
          "5",
          "India's Digital Personal Data Protection Act (DPDP Act, 2023) & User Rights",
          "Pursuant to India's Digital Personal Data Protection Act, 2023 (DPDP Act), you hold enforceable rights regarding your personal data: (1) Right to Information about your processed data; (2) Right to Correction and Completeness of inaccurate records; (3) Right to Erasure ('Right to be Forgotten') and account closure; and (4) Right to Withdraw Consent at any time. To exercise these rights, submit a formal request from your registered email to $GRIEVANCE_EMAIL.",
        ),
        LegalSection(
          "6",
          "Data Retention, Storage Limitation & Third-Party Sharing",
          "We retain your personal data only as long as your account remains active or as mandated by Indian statutory retention periods (tax, audit, and law enforcement compliance). We do not sell, rent, or trade your personal data. Limited sharing occurs strictly between assigned passengers and drivers during an active trip for coordination purposes.",
        ),
        LegalSection(
          "7",
          "Grievance Redressal Officer & Privacy Contact",
          "In compliance with applicable privacy laws and the IT Act, 2000, grievances, privacy inquiries, or DPDP Act requests must be addressed to our Grievance Officer: $GRIEVANCE_OFFICER_EN, $OPERATOR_NAME_EN — Email: $GRIEVANCE_EMAIL",
        ),
      )
    }
}

