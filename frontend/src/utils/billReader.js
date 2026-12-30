/**
 * Vendor bill reader: PDF text extraction, DOCX/DOC text extraction and
 * multilingual client-side OCR with image clean-up for photos/scanned PDFs.
 *
 * The extraction helper is pure so it can be unit-tested independently of
 * the browser OCR worker.
 */
import {
  detectLanguage,
  normalizeSourceText,
  toAsciiDigits,
  translateExtractedFields,
} from './billTranslator.js'

const GSTIN_PATTERN = /^\d{2}[A-Z]{5}\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]$/
const PAN_PATTERN = /^[A-Z]{5}\d{4}[A-Z]$/
const IFSC_PATTERN = /^[A-Z]{4}0[A-Z0-9]{6}$/
const MOBILE_PATTERN = /^[6-9]\d{9}$/

const PRIMARY_LANGUAGES = ['eng', 'hin', 'mar']
const FALLBACK_SCRIPT_GROUPS = [
  { code: 'tel', label: 'Telugu', script: /[\u0c00-\u0c7f]/ },
  { code: 'kan', label: 'Kannada', script: /[\u0c80-\u0cff]/ },
  { code: 'mal', label: 'Malayalam', script: /[\u0d00-\u0d7f]/ },
  { code: 'guj', label: 'Gujarati', script: /[\u0a80-\u0aff]/ },
  { code: 'tam', label: 'Tamil', script: /[\u0b80-\u0bff]/ },
  { code: 'ben', label: 'Bengali', script: /[\u0980-\u09ff]/ },
  { code: 'pan', label: 'Punjabi', script: /[\u0a00-\u0a7f]/ },
]
const SUPPORTED_EXTENSIONS = ['pdf', 'jpg', 'jpeg', 'png', 'webp', 'bmp', 'doc', 'docx']

const IFSC_BANK_MAP = {
  SBIN: 'State Bank of India',
  HDFC: 'HDFC Bank',
  ICIC: 'ICICI Bank',
  UTIB: 'Axis Bank',
  AXIS: 'Axis Bank',
  BARB: 'Bank of Baroda',
  BOBL: 'Bank of Baroda',
  MAHB: 'Bank of Maharashtra',
  PUNB: 'Punjab National Bank',
  CNRB: 'Canara Bank',
  UBIN: 'Union Bank of India',
  IDIB: 'IDBI Bank',
  IBKL: 'IDBI Bank',
  KKBK: 'Kotak Mahindra Bank',
  YESB: 'Yes Bank',
  INDB: 'IndusInd Bank',
  IDFB: 'IDFC FIRST Bank',
  FDRL: 'Federal Bank',
  CBIN: 'Central Bank of India',
  IOBA: 'Indian Bank',
  UCBA: 'UCO Bank',
  BKID: 'Bank of India',
  ORBC: 'Oriental Bank of Commerce',
  ANDB: 'Andhra Bank',
  CORP: 'Corporation Bank',
  ALLA: 'Allahabad Bank',
  SYNB: 'Syndicate Bank',
  VIJB: 'Vijaya Bank',
  DENO: 'Dena Bank',
  RATN: 'RBL Bank',
  BDBL: 'Bandhan Bank',
  AUBL: 'AU Small Finance Bank',
  ESFB: 'Equitas Small Finance Bank',
  JSFB: 'Jana Small Finance Bank',
  PSIB: 'Punjab & Sind Bank',
  SVCB: 'SVC Cooperative Bank',
  TJSB: 'TJSB Sahakari Bank',
  SRCB: 'Saraswat Co-operative Bank',
  PMCB: 'Punjab & Maharashtra Co-operative Bank',
  BACB: 'Bassein Catholic Co-operative Bank',
  APGB: 'Andhra Pragathi Grameena Bank',
}

const BANK_IFSC_PREFIX_BY_NAME = {
  'State Bank of India': 'SBIN',
  'HDFC Bank': 'HDFC',
  'ICICI Bank': 'ICIC',
  'Axis Bank': 'UTIB',
  'Bank of Baroda': 'BARB',
  'Bank of Maharashtra': 'MAHB',
  'Punjab National Bank': 'PUNB',
  'Canara Bank': 'CNRB',
  'Union Bank of India': 'UBIN',
  'IDBI Bank': 'IBKL',
  'Kotak Mahindra Bank': 'KKBK',
  'Yes Bank': 'YESB',
  'IndusInd Bank': 'INDB',
  'IDFC FIRST Bank': 'IDFB',
  'Federal Bank': 'FDRL',
  'Central Bank of India': 'CBIN',
  'Indian Bank': 'IOBA',
  'UCO Bank': 'UCBA',
  'Bank of India': 'BKID',
  'Punjab & Sind Bank': 'PSIB',
  'RBL Bank': 'RATN',
  'Bandhan Bank': 'BDBL',
  'AU Small Finance Bank': 'AUBL',
  'Saraswat Co-operative Bank': 'SRCB',
  'TJSB Sahakari Bank': 'TJSB',
  'SVC Cooperative Bank': 'SVCB',
}

const BANK_NAME_PATTERNS = [
  [/STATE\s+BANK\s+OF\s+INDIA|\bS[\s.]*B[\s.]*I\b/i, 'State Bank of India'],
  [/\bH[\s.]*D[\s.]*F[\s.]*C[\s.]*BANK\b/i, 'HDFC Bank'],
  [/\bI[\s.]*C[\s.]*I[\s.]*C[\s.]*I[\s.]*BANK\b/i, 'ICICI Bank'],
  [/\bA[\s.]*X[\s.]*I[\s.]*S[\s.]*BANK\b|\bU[\s.]*T[\s.]*I[\s.]*BANK\b/i, 'Axis Bank'],
  [/BANK\s+OF\s+BARODA|\bB[\s.]*O[\s.]*B\b/i, 'Bank of Baroda'],
  [/BANK\s+OF\s+MAHARASHTRA/i, 'Bank of Maharashtra'],
  [/PUNJAB\s+NATIONAL\s+BANK|\bP[\s.]*N[\s.]*B\b/i, 'Punjab National Bank'],
  [/CANARA\s+BANK/i, 'Canara Bank'],
  [/UNION\s+BANK\s+OF\s+INDIA/i, 'Union Bank of India'],
  [/\bI[\s.]*D[\s.]*B[\s.]*I[\s.]*BANK\b/i, 'IDBI Bank'],
  [/KOTAK\s+MAHINDRA\s+BANK/i, 'Kotak Mahindra Bank'],
  [/YES\s+BANK/i, 'Yes Bank'],
  [/INDUSIND\s+BANK/i, 'IndusInd Bank'],
  [/\bI[\s.]*D[\s.]*F[\s.]*C\s*(?:FIRST\s+)?BANK\b/i, 'IDFC FIRST Bank'],
  [/FEDERAL\s+BANK/i, 'Federal Bank'],
  [/CENTRAL\s+BANK\s+OF\s+INDIA/i, 'Central Bank of India'],
  [/INDIAN\s+BANK/i, 'Indian Bank'],
  [/UCO\s+BANK/i, 'UCO Bank'],
  [/BANK\s+OF\s+INDIA/i, 'Bank of India'],
  [/PUNJAB\s*(?:AND|&)\s*SIND\s+BANK/i, 'Punjab & Sind Bank'],
  [/\bR[\s.]*B[\s.]*L\s*BANK\b/i, 'RBL Bank'],
  [/BANDHAN\s+BANK/i, 'Bandhan Bank'],
  [/AU\s+SMALL\s+FINANCE\s+BANK/i, 'AU Small Finance Bank'],
  [/SARASWAT\s+(?:CO[\s-]*OP(?:ERATIVE)?\s*)?BANK/i, 'Saraswat Co-operative Bank'],
  [/TJSB\s+(?:SAHAKARI\s+)?BANK/i, 'TJSB Sahakari Bank'],
  [/SVC\s+(?:CO[\s-]*OP(?:ERATIVE)?\s*)?BANK/i, 'SVC Cooperative Bank'],
]

const BUSINESS_SUFFIX_PATTERN =
  /\b(?:PVT\.?|PRIVATE|LTD\.?|LIMITED|LLP|INC\.?|CORP\.?|CORPORATION|ENTERPRISES?|TRADERS?|TRADING|AGENC(?:Y|IES)|BHANDAR|BHOJANALAY(?:A)?|BHOJNALAY|RESTAURANT|HOTEL|LAWNS?|RESORT|CATERERS?|CATERING|TENT\s+HOUSE|TENT|STORE|STORES|MART|HOUSE|SERVICES?|SUPPLIERS?|INDUSTRIES|FOUNDATION|ASSOCIATES|BROTHERS?|AND\s+SONS|&\s*CO\.?|PRINTS?|PRINTERS?|GENERAL|ENGINEERING|SOLUTIONS|TECHNOLOGIES|TECH|AGRO|AGRITECH|PHARMA|DISTRIBUTORS?|EVENT\s+MANAGEMENT|EVENTS?|SOUND|LIGHTS?|STATIONERS?|TRANSPORT|TRAVELS?|MARKETING|CONSULTANCY|CONSULTANTS?|DIGITAL|STUDIO|MEDIA|ADVERTISING|ADVERTISEMENT|GRAPHICS?|MULTIMEDIA|SIGNAGE|PRINTS?|PRINTING|PRINTERS?|PRESS|COMPUTERS?|MOBILES?|ELECTRICALS?|ELECTRONICS?|HARDWARE|SANITARY|FURNITURE|FURNISHING|INTERIORS?|DECORATORS?|DECORATION|DECOR|MANDAP|LODGING|LODGE|GUEST\s+HOUSE|PHOTOGRAPHY|PHOTOGRAPHER|VIDEOGRAPHY|BANQUET|HALL)\b/i

const DEVANAGARI_BUSINESS_SUFFIX_PATTERN =
  /(?:कॅटरिंग|कैटरिंग|कैटरिग|कॅटरिग|केटरिंग|केटरिग|कॅटरर्स|केटरर्स|कैटरर्स|कैटरर|टेंट|टेन्ट|टेल्ट|तंबू|तम्बू|हाउस|हाऊस|हॉउस|हॉटेल|होटल|रेस्टॉरंट|रेस्टोरंट|रेस्टुरंट|भोजनालय|मंगल\s*कार्यालय|डेकोरेशन|साउंड|साऊंड|प्रिंटर्स|प्रिंटिंग|प्रेस|ट्रेडर्स|ट्रेडिंग|एंटरप्राइजेस?|स्टोअर|स्टोर्स|मार्ट|सर्व्हिसेस|सेवा|ट्रान्सपोर्ट|ट्रॅव्हल्स|ट्रॅवेल्स|टूर्स|इव्हेंट|मंडप|कॅटरर|आहार|भोजन|कंपनी|फर्म|व्यापारी|व्यापार|सप्लायर्स|एजन्सी|डिस्ट्रिब्युटर्स|हॉस्पिटल|मेडिकल|फार्मसी|क्लिनिक|बिल्डर्स|कन्स्ट्रक्शन|कॉन्ट्रॅक्टर|इंजिनियर्स|कन्सल्टंट्स|ऑटोमोबाइल्स|मोटर्स)/iu

// Common business suffixes and address words in other supported Indian scripts.
// These keep extraction automatic for Hindi/Marathi, Gujarati, Telugu, Tamil,
// Kannada, Bengali and Punjabi bills instead of relying on one bill's wording.
const REGIONAL_BUSINESS_SUFFIX_PATTERN =
  /(?:ટ્રેડર્સ|ટ્રેડિંગ|એન્ટરપ્રાઇઝ|કંપની|ફર્મ|સર્વિસીસ|સર્વિસ|સપ્લાયર્સ|પ્રિન્ટર્સ|કેટરર્સ|હોટેલ|રેસ્ટોરન્ટ|સ્ટોર|માર્ટ|એજન્સી|ડિસ્ટ્રિબ્યુટર્સ|ટ્રાન્સપોર્ટ|ટ્રાવેલ્સ|કન્સ્ટ્રક્શન|બિલ્ડર્સ|મેડિકલ|ફાર્મસી|ટ్రేడర్స్|క్యాటరింగ్|కేటరింగ్|కెటరింగ్|కేటరర్స్|టెంట్|హౌస్|ప్రింటింగ్|ప్రింటర్స్|స్టోర్|స్టోర్స్|ట్రేడర్స్|ట్రేడింగ్|ఎంటర్‌ప్రైజెస్|ఎంటర్‌ప్రైజ్|కంపెనీ|ఫర్మ్|సర్వీసెస్|సర్వీస్|సప్లయర్స్|ప్రింటర్స్|కేటరర్స్|హోటల్|రెస్టారెంట్|స్టోర్స్|స్టోర్|ఏజెన్సీ|డిస్ట్రిబ్యూటర్స్|ట్రాన్స్‌పోర్ట్|ట్రావెల్స్|కన్స్ట్రక్షన్|బిల్డర్స్|మెడికల్|ఫార్మసీ|டிரேடர்ஸ்|டிரேடிங்|என்டர்பிரைசஸ்|என்டர்பிரைஸ்|கம்பெனி|நிறுவனம்|சர்வீசஸ்|சர்வீஸ்|சப்ளையர்ஸ்|பிரிண்டர்ஸ்|கேட்டரர்ஸ்|ஹோட்டல்|உணவகம்|ஸ்டோர்ஸ்|ஸ்டோர்|ஏஜென்சி|டிஸ்ட்ரிபியூட்டர்ஸ்|டிரான்ஸ்போர்ட்|டிராவெல்ஸ்|கன்ஸ்ட்ரக்ஷன்|பில்டர்ஸ்|மெடிக்கல்|பார்மசி|ಟ್ರೇಡರ್ಸ್|ಟ್ರೇಡಿಂಗ್|ಎಂಟರ್‌ಪ್ರೈಸಸ್|ಎಂಟರ್‌ಪ್ರೈಸ್|ಕಂಪನಿ|ಸಂಸ್ಥೆ|ಕೇಟರಿಂಗ್|ಕೆಟರಿಂಗ್|ಕೇಟರರ್ಸ್|ಕೆಟರರ್ಸ್|ಟೆಂಟ್|ಹೌಸ್|ಪ್ರಿಂಟಿಂಗ್|ಪ್ರಿಂಟರ್ಸ್|ಸ್ಟೋರ್|ಸ್ಟೋರ್ಸ್|ಎಂಟರ್‌ಪ್ರೈಸಸ್|ಟ್ರೇಡರ್ಸ್|ಟ್ರೇಡಿಂಗ್|ಸರ್ವಿಸಸ್|ಸರ್ವಿಸ್|ಸಪ್ಲೈಯರ್ಸ್|ಹೋಟೆಲ್|ರೆಸ್ಟೋರೆಂಟ್|ಸ್ಟೋರ್ಸ್|ಸ್ಟೋರ್|ಏಜೆನ್ಸಿ|ಡಿಸ್ಟ್ರಿಬ್ಯೂಟರ್ಸ್|ಟ್ರಾನ್ಸ್‌ಪೋರ್ಟ್|ಟ್ರಾವೆಲ್ಸ್|ಕನ್ಸ್ಟ್ರಕ್ಷನ್|ಬಿಲ್ಡರ್ಸ್|ಮೆಡಿಕಲ್|ಫಾರ್ಮಸಿ|ট্রেডার্স|ট্রেডিং|এন্টারপ্রাইজ|কোম্পানি|সার্ভিসেস|সার্ভিস|সাপ্লায়ার্স|প্রিন্টার্স|কেটারার্স|হোটেল|রেস্টুরেন্ট|স্টোর|মার্ট|এজেন্সি|ডিস্ট্রিবিউটার্স|ট্রান্সপোর্ট|ট্রাভেলস|কনস্ট্রাকশন|বিল্ডার্স|মেডিকেল|ফার্মেসি|ਟ੍ਰੇਡਰਜ਼|ਟ੍ਰੇਡਿੰਗ|ਐਂਟਰਪ੍ਰਾਈਜ਼|ਕੰਪਨੀ|ਸਰਵਿਸਿਜ਼|ਸਪਲਾਇਰਜ਼|ਪ੍ਰਿੰਟਰਜ਼|ਕੇਟਰਰਸ|ਹੋਟਲ|ਰੈਸਟੋਰੈਂਟ|ਸਟੋਰ|ਮਾਰਟ|ਏਜੰਸੀ|ਡਿਸਟ੍ਰੀਬਿਊਟਰਜ਼|ਟਰਾਂਸਪੋਰਟ|ਟ੍ਰੈਵਲਜ਼|ਕੰਸਟ੍ਰਕਸ਼ਨ|ਬਿਲਡਰਜ਼|ਮੈਡੀਕਲ|ਫਾਰਮੇਸੀ|കാറ്ററിംഗ്|ക്യാറ്ററിംഗ്|കേറ്ററിംഗ്|കാറ്ററേഴ്സ്|ടെന്റ്|ഹൗസ്|പ്രിന്റിംഗ്|പ്രസ്സ്|പ്രിന്റേഴ്സ്|ട്രേഡേഴ്സ്|എന്റർപ്രൈസ്|എന്റർപ്രൈസസ്|കമ്പനി|സർവീസസ്|സർവീസ്|സ്റ്റോർ|സ്റ്റോറുകൾ|ഹോട്ടൽ|റസ്റ്റോറന്റ്|ട്രാൻസ്പോർട്ട്|ട്രാവൽസ്|ബിൽഡേഴ്സ്|കൺസ്ട്രക്ഷൻ|മെഡിക്കൽ|ഫാർമസി|ഏജൻസി|ഡിസ്ട്രിബ്യൂട്ടേഴ്സ്|സപ്ലയേഴ്സ്|ഇൻഡസ്ട്രീസ്)/iu

const REGIONAL_ADDRESS_LABEL_PATTERN =
  /(?:સરનામું|સરનામુ|એડ્રેસ|చిరునామా|చిరునామ|முகவரி|விலாசம்|ವಿಳಾಸ|ಪತ್ತೆ|വിലാസം|ঠিকানা|ਪਤਾ)\s*[:\-]?\s*(.*)$/iu

const REGIONAL_ADDRESS_KEYWORD_PATTERN =
  /(?:रोड|मार्ग|नगर|कॉलनी|गल्ली|चौक|प्लॉट|सेक्टर|तालुका|जिल्हा|जिला|પિન|રોડ|માર્ગ|નગર|કોલોની|ગલી|ચોક|પ્લોટ|સેક્ટર|તાલુકો|જિલ્લો|జిల్లా|తాలూకా|సెక్టార్|ప్లాట్|వీధి|కాలనీ|నగర్|రోడ్|మార్గం|నాకా|ద్వార|ముందు|బడావణి|பின்|மாவட்டம்|தாலுகா|செக்டர்|பிளாட்|தெரு|காலனி|நகர்|சாலை|ರಸ್ತೆ|ಮಾರ್ಗ|ನಗರ|ಕಾಲೋನಿ|ಬೀದಿ|ಪ್ಲಾಟ್|ಸೆಕ್ಟರ್|ತಾಲೂಕು|ಜಿಲ್ಲೆ|ಪಿನ್|ನಾಕಾ|ದ್ವಾರ|ಮುಂಡೆ|ಬಡಾವಣೆ|ಗ್ರಾಮ|ಪಟ್ಟಣ|রোড|রাস্তা|নগর|কলোনি|গলি|প্লট|সেক্টর|তালুক|জেলা|পিন|ਰੋਡ|ਸੜਕ|ਨਗਰ|ਕਲੋਨੀ|ਗਲੀ|ਪਲਾਟ|ਸੈਕਟਰ|ਤਹਿਸੀਲ|ਜ਼ਿਲ੍ਹਾ|ਪਿੰਨ|റോഡ്|റോഡ|വീഥി|നഗർ|കോളനി|ജില്ല|താലൂക്ക്|പിൻ|നഗരം|ഗ്രാമം|വിലാസം)/iu

const REGIONAL_ADDRESS_STOP_PATTERN =
  /(?:મોબાઇલ|મોબાઈલ|ફોન|ઇમેઇલ|ઇમેલ|જીએસટી|બિલ\s*નં|બિલ\s*નંબર|మొబైల్|ఫోన్|ఇమెయిల్|జీఎస్టీ|బిల్లు\s*నం|பில்\s*எண்|ஜிஎஸ்டி|மின்னஞ்சல்|மொபைல்|தொலைபேசி|ಮೊಬೈಲ್|ಫೋನ್|ಇಮೇಲ್|ಜಿಎಸ್ಟಿ|ಬಿಲ್\s*ಸಂಖ್ಯೆ|মোবাইল|ফোন|ইমেল|জিএসটি|বিল\s*নং|ਮੋਬਾਈਲ|ਫੋਨ|ਈਮੇਲ|ਜੀਐਸਟੀ|ਬਿੱਲ\s*ਨੰ|മൊബൈൽ|ഫോൺ|ഇമെയിൽ|ജിഎസ്ടി|ബിൽ\s*നം|ബിൽ\s*നമ്പർ)/iu

const REGIONAL_BUYER_PATTERN =
  /(?:બિલ\s*ટુ|ખરીદનાર|ગ્રાહક|బిల్లు\s*టు|కొనుగోలుదారు|వినియోగదారు|శ్రీమాన్|శ్రీమన్|பில்\s*டு|வாங்குபவர்|வாடிக்கையாளர்|ಬಿಲ್\s*ಟು|ಖರೀದಿದಾರ|ಗ್ರಾಹಕ|ಶ್ರೀಮಾನ್|ಶ್ರೀಮನ್|বিল\s*টু|ক্রেতা|গ্রাহক|ਬਿਲ\s*ਟੂ|ਖਰੀਦਦਾਰ|ਗਾਹਕ|ബിൽ\s*ടു|വാങ്ങുന്നയാൾ|ഉപഭോക്താവ്)/iu

const REGIONAL_INVOICE_WORD_PATTERN =
  /^(?:ઇન્વોઇસ|બિલ|ટૅક્સ\s*ઇન્વોઇસ|ఇన్‌వాయిస్|బిల్లు|పన్ను\s*ఇన్‌వాయిస్|விலைப்பட்டியல்|பில்|வரி\s*விலைப்பட்டியல்|ಇನ್‌ವಾಯ್ಸ್|ಬಿಲ್|ತೆರಿಗೆ\s*ಇನ್‌ವಾಯ್ಸ್|চালান|বিল|কর\s*চালান|ਇਨਵੌਇਸ|ਬਿਲ|ਟੈਕਸ\s*ਇਨਵੌਇਸ|इनव्हॉइस|बिल|कर\s*बीजक|ഇൻവോയ്സ്|ബിൽ|നികുതി\s*ഇൻവോയ്സ്)\b/iu

const VENDOR_STOP_LINE_PATTERN =
  /^(?:(?:TAX|PROFORMA|RETAIL|SIMPLIFIED)\s+)?(?:INVOICE|BILL|QUOTATION|ESTIMATE|CASH\s+MEMO|DELIVERY\s+CHALLAN|PURCHASE\s+ORDER|WORK\s+ORDER|CREDIT\s+NOTE|DEBIT\s+NOTE|RECEIPT|STATEMENT|ORIGINAL|DUPLICATE|TRIPLICATE)\b|^(?:GSTIN|GSTN|GST\s*(?:NO|IN|NUMBER|REG)|PAN\b|IFSC\b|ACCOUNT\b|BANK\s*(?:DETAILS|NAME|A\/C)|MOBILE\b|PHONE\b|EMAIL\b|WEBSITE\b|ADDRESS\b|DATE\b|INVOICE\s*(?:NO|NUMBER|DATE)|BILL\s*(?:NO|NUMBER|DATE)|PLACE\s+OF\s+SUPPLY|TERMS\b|TOTAL\b|AMOUNT\b|TAXABLE\b|CGST\b|SGST\b|IGST\b|HSN\b|SAC\b|QTY\b|RATE\b|DESCRIPTION\b|SL\s*NO|E[\s-]?WAY|IRN\b|SIGNATURE\b|DECLARATION\b|BILL\s*TO|SHIP\s*TO|SHIPPED\s*TO|CONSIGNEE\b|BUYER\b|CUSTOMER\b|RECEIVER\b)/i

const SERVICE_RULES = [
  [/\bFARMER\s+MEETING\b|\bFARMERS?\s+MEET\b|शेतकरी\s*बैठक|કિસાન\s*બેઠક|రైతు\s*సమావేశం|விவசாயி\s*கூட்டம்|ರೈತ\s*ಸಭೆ|কৃষক\s*সভা|ਕਿਸਾਨ\s*ਮੀਟਿੰਗ|കർഷക\s*മീറ്റിംഗ്/iu, 'Farmer Meeting Services'],
  [/\bCATER(?:ING|ERS?)\b|\bBHOJANALAY|\bMEAL\s+SUPPL|\bFOOD\s+SUPPL|\bRESTAURANT\b|कॅटरिंग|कैटरिंग|कैटरिग|कॅटरिग|केटरिंग|केटरिग|कॅटरर्स|केटरर्स|कैटरर्स|कैटरर|भोजनालय|ભોજન|કેટરિંગ|ભોજનાલય|భోజనం|విందు|కేటరింగ్|క్యాటరింగ్|కెటరింగ్|உணவு|விருந்து|கேட்டரிங்|ಊಟ|ಭೋಜನ|ಕೇಟರಿಂಗ್|ಕೆಟರಿಂಗ್|ಅಡುಗೆ|খাবার|ভোজ|কেটারিং|ਭੋਜਨ|ਖਾਣਾ|ਕੇਟਰਿੰਗ|കാറ്ററിംഗ്|ക്യാറ്ററിംഗ്|കേറ്ററിംഗ്|ഭക്ഷണം|വിഭവങ്ങൾ/iu, 'Catering'],
  [/\bTENT\b|\bMANDAP\b|\bFURNITURE\b|\bCHAIRS?\b|\bTABLES?\b|\bSTALL\b|टेंट|टेन्ट|टेल्ट|तंबू|तम्बू|मंडप|फर्निचर|ટેન્ટ|મંડપ|તંબૂ|టెంట్|మండపం|గుడారం|டெண்ட்|பந்தல்|கூடாரம்|ಟೆಂಟ್|ಮಂಟಪ|ಗುಡಾರ|টেন্ট|প্যান্ডেল|তাঁবু|ਟੈਂਟ|ਮੰਡਪ|ਤੰਬੂ|ടെന്റ്|മണ്ഡപം|കൂടാരം/iu, 'Tent House & Furniture'],
  [/\bSOUND\b|\bLIGHT(?:ING|S)?\b|\bDJ\b|\bAUDIO\b|\bMIC(?:ROPHONE)?\b|साउंड|साऊंड|डीजे|ऑडिओ|लाईट|સાઉન્ડ|લાઇટ|ડીજે|సౌండ్|లైట్|డీజే|ஒலி|விளக்கு|டிஜே|ಸೌಂಡ್|ಬೆಳಕು|ಡಿಜೆ|সাউন্ড|আলো|ডিজে|ਸਾਊਂਡ|ਲਾਈਟ|ਡੀਜੇ|സൗണ്ട്|ലൈറ്റ്|ഡിജെ/iu, 'Sound & Lighting'],
  [/\bPRINT(?:ING)?\b|\bSTATIONER(?:Y|S)\b|\bXEROX\b|\bBANNER\b|\bFLEX\b|\bVISITING\s+CARD\b|\bINVITATION\b|प्रिंटिंग|छपाई|झेरॉक्स|बॅनर|बैनर|फ्लेक्स|પ્રિન્ટિંગ|બેનર|ફ્લેક્સ|સ્ટેશનરી|ప్రింటింగ్|బ్యానర్|ఫ్లెక్స్|స్టేషనరీ|பிரிண்டிங்|பேனர்|ஃப்ளெக்ஸ்|ஸ்டேஷனரி|ಪ್ರಿಂಟಿಂಗ್|ಬ್ಯಾನರ್|ಫ್ಲೆಕ್ಸ್|ಸ್ಟೇಷನರಿ|প্রিন্টিং|ব্যানার|ফ্লেক্স|স্টেশনারি|ਪ੍ਰਿੰਟਿੰਗ|ਬੈਨਰ|ਫਲੈਕਸ|ਸਟੇਸ਼ਨਰੀ|പ്രിന്റിംഗ്|ബാനർ|ഫ്ലെക്സ്|സ്റ്റേഷനറി/iu, 'Printing & Stationery'],
  [/\bTRANSPORT\b|\bTRAVELS?\b|\bVEHICLES?\b|\bCAR\s+RENT\b|\bLOGISTICS?\b|ट्रान्सपोर्ट|ट्रॅव्हल्स|वाहतूक|ટ્રાન્સપોર્ટ|ટ્રાવેલ્સ|વાહન|ట్రాన్స్‌పోర్ట్|ట్రావెల్స్|வாகனம்|டிரான்ஸ்போர்ட்|டிராவெல்ஸ்|ಟ್ರಾನ್ಸ್‌ಪೋರ್ಟ್|ಟ್ರಾವೆಲ್ಸ್|পরিবহন|ট্রান্সপোর্ট|ਟਰਾਂਸਪੋਰਟ|ਟ੍ਰੈਵਲਜ਼|ട്രാൻസ്പോർട്ട്|ട്രാവൽസ്|വാഹനം/iu, 'Transport & Vehicles'],
  [/\bEVENT\s+MANAGEMENT\b|इव्हेंट\s*मॅनेजमेंट|ઇવેન્ટ\s*મેનેજમેન્ટ|ఈవెంట్\s*మేనేజ్‌మెంట్|நிகழ்வு\s*நிர்வாகம்|ಈವೆಂಟ್\s*ನಿರ್ವಹಣೆ|ইভেন্ট\s*ম্যানেজমেন্ট|ਇਵੈਂਟ\s*ਮੈਨੇਜਮੈਂਟ|ഇവന്റ്\s*മാനേജ്മെന്റ്/iu, 'Event Management'],
  [/\bHALL\s+RENT\b|\bVENUE\b|\bLAWNS?\b|\bRESORT\b|हॉल|लॉन|लॉन्स|रिसॉर्ट|હોલ|લોન|રિસોર્ટ|హాల్|లాన్స్|రిసార్ట్|அரங்கம்|மண்டபம்|ರಿಸಾರ್ಟ್|ಹಾಲ್|লন|হল|ਰਿਸੋਰਟ|ਹਾਲ|ਲਾਨ|ഹാൾ|ലോൺ|റിസോർട്ട്/iu, 'Venue / Hall'],
]

/* --------------------------------------------------------------------------
 * Text normalisation and value cleaning
 * -------------------------------------------------------------------------- */

function normalizeUnicodeDigits(value) {
  return String(value || '').replace(/[\u0660-\u0669\u06f0-\u06f9\u0966-\u096f\u09e6-\u09ef\u0a66-\u0a6f\u0ae6-\u0aef\u0be6-\u0bef\u0c66-\u0c6f\u0ce6-\u0cef\u0d66-\u0d6f]/g, (digit) => {
    const code = digit.charCodeAt(0)
    const bases = [0x0660, 0x06f0, 0x0966, 0x09e6, 0x0a66, 0x0ae6, 0x0be6, 0x0c66, 0x0ce6, 0x0d66]
    const base = bases.find((candidate) => code >= candidate && code <= candidate + 9)
    return base == null ? digit : String(code - base)
  })
}

function normalizeText(raw) {
  return normalizeUnicodeDigits(
    String(raw || '')
      .replace(/\r\n?/g, '\n')
      .replace(/[\u200b-\u200f\u2060\ufeff]/g, '')
      .replace(/[\u00a0\u2007\u202f]/g, ' ')
      .replace(/[|¦]/g, ' ')
      .replace(/[“”]/g, '"')
      .replace(/[‘’]/g, "'"),
  )
    .replace(/[ \t]+/g, ' ')
    .replace(/\n[ \t]+/g, '\n')
    .replace(/[ \t]+\n/g, '\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
    .normalize('NFC')
}

function getLines(text) {
  return normalizeText(text)
    .split('\n')
    .map((line) => line.replace(/\s+/g, ' ').trim())
    .filter(Boolean)
}

function compactAlnum(value) {
  return String(value || '')
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, '')
}

/**
 * Take the part of a line after a label/colon so label words such as
 * "IFSC Code" are never mistaken for part of the value during scanning.
 */
function fieldValueSegment(line) {
  const parts = String(line || '').split(/[:\uFF1A]/)
  if (parts.length > 1) {
    const tail = parts.slice(1).join(' ').trim()
    if (compactAlnum(tail).length >= 6) return tail
  }
  return (
    String(line || '')
      .replace(
        /^(?:IFSC(?:\s*CODE)?|IFS\s*CODE|BANK\s*CODE|GSTIN|GST(?:\s*(?:IN|NO|NUMBER|REG(?:ISTRATION)?))?|PAN(?:\s*(?:NO|NUMBER))?)\b[\s.\-:#]*/i,
        '',
      )
      .trim() || line
  )
}

function meaningfulLength(value) {
  return (String(value || '').match(/[\p{L}\p{N}]/gu) || []).length
}

function trimLabelValue(value) {
  return String(value || '')
    .replace(/^[\s:.\-–—]+/, '')
    .replace(/[\s:.\-–—]+$/, '')
    .trim()
}

function titleCaseIfUpper(value) {
  if (!value || value !== value.toUpperCase() || !/[A-Z]/.test(value)) return value
  return value
    .toLowerCase()
    .replace(/\b([a-z])/g, (match) => match.toUpperCase())
}

/* --------------------------------------------------------------------------
 * Pattern scanners with OCR-confusion correction
 * -------------------------------------------------------------------------- */

function expectedGstinCheckCharacter(first14) {
  const chars = '0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ'
  let sum = 0
  for (let index = 0; index < 14; index += 1) {
    const value = chars.indexOf(first14[index])
    if (value < 0) return null
    const factor = index % 2 === 0 ? 1 : 2
    const product = value * factor
    sum += Math.floor(product / 36) + (product % 36)
  }
  return chars[(36 - (sum % 36)) % 36]
}

function isValidGstinChecksum(gstin) {
  return (
    gstin.length === 15 &&
    expectedGstinCheckCharacter(gstin.slice(0, 14)) === gstin.slice(14)
  )
}

function normalizeGstinWindow(window) {
  if (window.length !== 15) return null
  const chars = window.split('')
  const fixDigit = (index) => {
    if ('OQD'.includes(chars[index])) chars[index] = '0'
    else if ('IL'.includes(chars[index])) chars[index] = '1'
    else if (chars[index] === 'T') chars[index] = '1'
    else if (chars[index] === 'S') chars[index] = '5'
    else if (chars[index] === 'B') chars[index] = '8'
    else if (chars[index] === 'Z') chars[index] = '2'
  }
  const fixLetter = (index) => {
    if (chars[index] === '0') chars[index] = 'O'
    else if (chars[index] === '1') chars[index] = 'I'
    else if (chars[index] === '5') chars[index] = 'S'
    else if (chars[index] === '8') chars[index] = 'B'
    else if (chars[index] === '2') chars[index] = 'Z'
  }
  ;[0, 1, 7, 8, 9, 10].forEach(fixDigit)
  ;[2, 3, 4, 5, 6, 11].forEach(fixLetter)
  if (chars[12] === '0') chars[12] = 'O'
  if (chars[13] === '2') chars[13] = 'Z'
  const first14 = chars.slice(0, 14).join('')
  if (!/^\d{2}[A-Z]{5}\d{4}[A-Z][1-9A-Z]Z$/.test(first14)) return null
  // OCR often confuses the checksum character (5/S, 2/Z, 8/B, 0/O, 1/I).
  // Derive it from the first 14 characters instead of trusting the glyph.
  chars[14] = expectedGstinCheckCharacter(first14) || chars[14]
  const candidate = chars.join('')
  return GSTIN_PATTERN.test(candidate) ? candidate : null
}

function normalizePanWindow(window) {
  if (window.length !== 10) return null
  const chars = window.split('')
  ;[0, 1, 2, 3, 4, 9].forEach((index) => {
    if (chars[index] === '0') chars[index] = 'O'
    else if (chars[index] === '1') chars[index] = 'I'
    else if (chars[index] === '5') chars[index] = 'S'
    else if (chars[index] === '8') chars[index] = 'B'
    else if (chars[index] === '2') chars[index] = 'Z'
  })
  ;[5, 6, 7, 8].forEach((index) => {
    if ('OQD'.includes(chars[index])) chars[index] = '0'
    else if ('IL'.includes(chars[index])) chars[index] = '1'
    else if (chars[index] === 'S') chars[index] = '5'
    else if (chars[index] === 'B') chars[index] = '8'
    else if (chars[index] === 'Z') chars[index] = '2'
  })
  const candidate = chars.join('')
  return PAN_PATTERN.test(candidate) ? candidate : null
}

function normalizeIfscWindow(window) {
  if (window.length !== 11) return null
  const chars = window.split('')
  ;[0, 1, 2, 3].forEach((index) => {
    if (chars[index] === '0') chars[index] = 'O'
    else if (chars[index] === '1') chars[index] = 'I'
    else if (chars[index] === '5') chars[index] = 'S'
    else if (chars[index] === '8') chars[index] = 'B'
    else if (chars[index] === '2') chars[index] = 'Z'
  })
  if ('OQD'.includes(chars[4])) chars[4] = '0'
  if (chars[4] !== '0') return null
  ;[5, 6, 7, 8, 9, 10].forEach((index) => {
    if (chars[index] === 'O') chars[index] = '0'
    else if (chars[index] === 'I') chars[index] = '1'
  })
  const candidate = chars.join('')
  return IFSC_PATTERN.test(candidate) ? candidate : null
}

function scanPatternCandidates(text, length, normaliser, contextPattern) {
  const lines = getLines(text)
  const found = new Map()
  const push = (candidate, score) => {
    if (!candidate) return
    const previous = found.get(candidate)
    if (previous == null || score > previous) found.set(candidate, score)
  }

  lines.forEach((line, index) => {
    const upper = line.toUpperCase()
    const hasContext = Boolean(contextPattern && contextPattern.test(upper))
    const segment = fieldValueSegment(line)
    const compact = compactAlnum(segment)
    for (let start = 0; start + length <= compact.length; start += 1) {
      const window = compact.slice(start, start + length)
      const candidate = normaliser(window)
      if (candidate) {
        push(candidate, (hasContext ? 25 : 1) + (hasContext && contextPattern.test(segment) ? 4 : 0))
      }
    }
    // Label on one line and the value on the next line (only when the
    // label line itself does not already contain a usable value).
    if (hasContext && compact.length < length && lines[index + 1]) {
      const nextCompact = compactAlnum(fieldValueSegment(lines[index + 1]))
      for (let start = 0; start + length <= nextCompact.length; start += 1) {
        const candidate = normaliser(nextCompact.slice(start, start + length))
        if (candidate) push(candidate, 21)
      }
    }
  })

  // Wrapped values: scan the compacted document at a lower score as fallback.
  const whole = compactAlnum(normalizeText(text))
  for (let start = 0; start + length <= whole.length; start += 1) {
    const candidate = normaliser(whole.slice(start, start + length))
    if (candidate && !found.has(candidate)) push(candidate, 0)
  }

  return [...found.entries()]
    .map(([value, score]) => ({ value, score }))
    .sort((left, right) => right.score - left.score)
}

function pickGstNumber(text) {
  const normalized = normalizeText(text)
  const upper = normalized.toUpperCase()
  const candidates = new Map()
  const push = (value, score) => {
    const previous = candidates.get(value)
    if (previous == null || score > previous) candidates.set(value, score)
  }

  const exactPattern = /\b\d{2}[A-Z]{5}\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]\b/g
  for (const match of upper.matchAll(exactPattern)) {
    const around = upper.slice(Math.max(0, match.index - 120), match.index + 140)
    const checksumValid = isValidGstinChecksum(match[0])
    let score = checksumValid ? 42 : 12
    if (/\bGST|GOODS\s*(?:AND|&)\s*SERVICES/.test(around)) score += 25
    push(match[0], score)
  }

  const scanned = scanPatternCandidates(
    text,
    15,
    normalizeGstinWindow,
    /\bGST(?:IN|N|NO|NUMBER|REG(?:ISTRATION)?(?:\s*(?:NO|NUMBER))?)?\b|GOODS\s*(?:AND|&)\s*SERVICES/,
  )
  scanned.forEach((candidate) => {
    if (candidate.score < 10) return
    push(candidate.value, candidate.score + (isValidGstinChecksum(candidate.value) ? 30 : 0))
  })

  const sorted = [...candidates.entries()]
    .map(([value, score]) => ({ value, score }))
    .sort((left, right) => right.score - left.score)
  return sorted[0]?.score >= 15 ? sorted[0].value : null
}

function pickPanNumber(text) {
  const normalized = normalizeText(text)
  const upper = normalized.toUpperCase()
  const candidates = new Map()
  const push = (value, score) => {
    const previous = candidates.get(value)
    if (previous == null || score > previous) candidates.set(value, score)
  }

  for (const match of upper.matchAll(/\b[A-Z]{5}\d{4}[A-Z]\b/g)) {
    const around = upper.slice(Math.max(0, match.index - 100), match.index + 120)
    const score = 6 + (/\bPAN\b|PERMANENT\s+ACCOUNT|INCOME\s+TAX/.test(around) ? 25 : 0)
    push(match[0], score)
  }

  const scanned = scanPatternCandidates(
    text,
    10,
    normalizePanWindow,
    /\bPAN\b|PERMANENT\s+ACCOUNT|INCOME\s+TAX/,
  )
  scanned.forEach((candidate) => {
    if (candidate.score >= 10) push(candidate.value, candidate.score)
  })

  const sorted = [...candidates.entries()]
    .map(([value, score]) => ({ value, score }))
    .sort((left, right) => right.score - left.score)
  return sorted[0]?.score >= 6 ? sorted[0].value : null
}

function pickIfscCode(text, bankName) {
  const normalized = normalizeText(text)
  const upper = normalized.toUpperCase()
  const candidates = new Map()
  const push = (value, score) => {
    if (!value) return
    const previous = candidates.get(value)
    if (previous == null || score > previous) candidates.set(value, score)
  }

  for (const match of upper.matchAll(/\b[A-Z]{4}[0O][A-Z0-9]{6}\b/g)) {
    const candidate = normalizeIfscWindow(match[0])
    if (!candidate) continue
    const around = upper.slice(Math.max(0, match.index - 100), match.index + 120)
    let score = 8
    if (/\bIFSC\b|IFS\s*CODE|BANK\s*CODE/.test(around)) score += 25
    if (IFSC_BANK_MAP[candidate.slice(0, 4)]) score += 20
    push(candidate, score)
  }

  const scanned = scanPatternCandidates(
    text,
    11,
    normalizeIfscWindow,
    /\bIFSC\b|IFS\s*CODE|BANK\s*CODE/,
  )
  scanned.forEach((candidate) => {
    if (candidate.score < 10) return
    push(
      candidate.value,
      candidate.score + (IFSC_BANK_MAP[candidate.value.slice(0, 4)] ? 20 : 0),
    )
  })

  // Recovery: some OCR engines misread the 4-letter bank prefix while still
  // reading the 0 + 6-character branch code correctly. Combine the branch code
  // with the known bank's IFSC prefix when the bank name was recognised.
  const bankPrefix = bankName ? BANK_IFSC_PREFIX_BY_NAME[bankName] : null
  if (bankPrefix) {
    getLines(text).forEach((line) => {
      if (!/\bIFSC\b|IFS\s*CODE|BANK\s*CODE/i.test(line)) return
      const compact = compactAlnum(fieldValueSegment(line))
      if (compact.length < 7) return
      const branch = compact.slice(-7)
      if (/^0[A-Z0-9]{6}$/.test(branch)) {
        const repaired = `${bankPrefix}${branch}`
        if (IFSC_PATTERN.test(repaired)) push(repaired, 40)
      }
    })
  }

  const sorted = [...candidates.entries()]
    .map(([value, score]) => ({ value, score }))
    .sort((left, right) => right.score - left.score)
  return sorted[0]?.score >= 10 ? sorted[0].value : null
}

/* --------------------------------------------------------------------------
 * Field extractors
 * -------------------------------------------------------------------------- */

function extractRuns(value) {
  const runs = []
  const segments = String(value || '').split(/\s{2,}|\t+/)
  const pushDigits = (raw) => {
    const digits = String(raw || '').replace(/\D/g, '')
    if (digits.length >= 9 && digits.length <= 18) runs.push(digits)
  }

  segments.forEach((segment) => {
    for (const match of segment.matchAll(
      /(?<![A-Z0-9])(?:\+?91[\s-]?)?\d[\d\s-]{7,24}\d(?![A-Z0-9])/gi,
    )) {
      pushDigits(match[0])
    }
  })
  if (runs.length === 0) {
    for (const match of String(value || '').matchAll(/\d{9,18}/g)) {
      pushDigits(match[0])
    }
  }
  return runs
}

function extractBankAccount(text, ifsc) {
  const lines = getLines(text)
  const candidates = new Map()
  const add = (digits, score) => {
    if (!/^\d{9,18}$/.test(digits)) return
    const previous = candidates.get(digits)
    if (previous == null || score > previous) candidates.set(digits, score)
  }

  const accountLabel =
    /\b(?:A\s*[\/\\]\s*C|A[Il1]c|ACC(?:OUNT)?|ACCT|BANK\s+A\s*[\/\\]?\s*C|BENEFICIARY\s+ACCOUNT)\b/i
  const avoidPattern =
    /\bGSTIN\b|\bGST\b|\bPAN\b|\bMOBILE\b|\bPHONE\b|\bCONTACT\b|\bINVOICE\s*(?:NO|NUMBER)\b|\bBILL\s*NO\b|\bDATE\b|\bPIN\s*CODE\b|\bARN\b|\bIRN\b|\bUPI\b/i
  const bankContext = /\bBANK\b|\bBRANCH\b|\bIFSC\b|\bBENEFICIARY\b/i

  const evaluate = (line, baseScore) => {
    const hasLabel = accountLabel.test(line)
    const hasAvoid = avoidPattern.test(line)
    const context = bankContext.test(line)
    let score = baseScore
    if (hasLabel) score += 100
    if (context) score += 25
    if (hasAvoid && !hasLabel) score -= 110
    if (score <= 0) return
    for (const run of extractRuns(line)) {
      let candidateScore = score
      if (hasLabel) candidateScore += 15
      if (run.length === 10 && /^[6-9]/.test(run)) candidateScore -= 35
      add(run, candidateScore)
    }
  }

  lines.forEach((line, index) => {
    evaluate(line, 0)
    const hasLabel = accountLabel.test(line)
    if (hasLabel && lines[index + 1]) {
      const next = lines[index + 1]
      if (!avoidPattern.test(next) && /^[\d\s\-/]+$/.test(next)) {
        for (const run of extractRuns(next)) add(run, 110)
      }
    }
    if (index > 0 && accountLabel.test(lines[index - 1]) && !avoidPattern.test(line)) {
      for (const run of extractRuns(line)) add(run, 100)
    }
  })

  if (ifsc) {
    const ifscIndex = lines.findIndex((line) => compactAlnum(line).includes(ifsc))
    const labelIndex = lines.findIndex((line) => /\bIFSC\b|IFS\s*CODE|BANK\s*CODE/i.test(line))
    const anchorIndex = ifscIndex >= 0 ? ifscIndex : labelIndex
    if (anchorIndex >= 0) {
      ;[-2, -1, 1, 2].forEach((offset) => {
        const line = lines[anchorIndex + offset]
        if (!line || avoidPattern.test(line)) return
        for (const run of extractRuns(line)) add(run, 55)
      })
    }
  }

  const sorted = [...candidates.entries()]
    .map(([value, score]) => ({ value, score }))
    .sort((left, right) => right.score - left.score)
  return sorted[0]?.score >= 20 ? sorted[0].value : null
}

const BANK_LOCATION_PATTERN =
  /\b(?:OPP\.?|OPPOSITE|NEAR|ROAD|RD\.?|STREET|NAGAR|COLONY|LANE|DIST\.?|DISTRICT|TALUKA|TALUK|PIN\s*CODE|PINCODE|ADDRESS)\b/i
const BANK_DETAILS_CONTEXT = /\b(?:A\/C|ACCOUNT|IFSC|BRANCH|BENEFICIARY|BANK\s*NAME)\b/i

function isBankLocationMention(line) {
  const text = String(line || '')
  return BANK_LOCATION_PATTERN.test(text) && !BANK_DETAILS_CONTEXT.test(text)
}

function cleanBankName(raw) {
  const rawValue = String(raw || '')
  if (isBankLocationMention(rawValue)) return null
  let value = rawValue.replace(/\s+/g, ' ').trim()
  value = trimLabelValue(value)
  if (!/^[\p{L}\p{N}]/u.test(value)) return null
  value = value
    .replace(/\b(?:account|a\/c|ifsc|branch|address|mobile|phone)\b.*$/i, '')
    .replace(/\s+(?:por|prop|proprietor(?:ess)?|pro\.?|c\/o|care\s+of)\b\.?\s+.*$/i, '')
    .replace(/[,|].*$/, '')
    .replace(/[.\-–—:\s]+$/, '')
    .trim()
  if (!value || value.length < 3 || value.length > 80) return null
  if (!/[\p{L}]{3,}/u.test(value)) return null
  if (/^(?:BANK\s*(?:DETAILS?|NAME|ACCOUNT|A\/C|STATEMENT|BRANCH|CODE)|BENEFICIARY|ACCOUNT|IFSC|DETAILS?|NAME)$/i.test(value)) {
    return null
  }
  return titleCaseIfUpper(value)
}

function finalBankName(candidate) {
  return matchKnownBank(candidate) || candidate
}

/** Collapse spaces and return the canonical bank name when it is recognised. */
export function normalizeBankName(raw) {
  const candidate = cleanBankName(raw)
  return candidate ? finalBankName(candidate) : ''
}

function extractBankName(text, ifsc) {
  const lines = getLines(text)
  const explicitLabel =
    /\b(?:BANK\s*NAME|BENEFICIARY\s*BANK(?:\s*NAME)?|BANKER(?:'S)?(?:\s*NAME)?)\b\s*[:\-]?\s*(.*)$/i
  const genericLabel = /\bBANK\b\s*[:\-]\s*(.*)$/i

  for (let index = 0; index < lines.length; index += 1) {
    const line = lines[index]
    const explicit = line.match(explicitLabel)
    if (explicit) {
      let candidate = cleanBankName(explicit[1])
      if (!candidate && lines[index + 1] && !/^\d/.test(lines[index + 1])) {
        candidate = cleanBankName(lines[index + 1])
      }
      if (candidate) return finalBankName(candidate)
    }
    const generic = line.match(genericLabel)
    if (generic) {
      const candidate = cleanBankName(generic[1])
      if (candidate) return finalBankName(candidate)
    }
  }

  let knownInText = null
  for (const line of lines) {
    if (isBankLocationMention(line)) continue
    const known = matchKnownBank(line)
    if (known) {
      knownInText = known
      break
    }
  }
  if (knownInText) return knownInText

  if (ifsc) {
    const prefix = ifsc.slice(0, 4)
    if (IFSC_BANK_MAP[prefix]) return IFSC_BANK_MAP[prefix]
  }

  for (const line of lines) {
    if (!/\bBANK\b/i.test(line)) continue
    if (isBankLocationMention(line)) continue
    if (/\b(?:BANK\s*(?:DETAILS?|STATEMENT|ACCOUNT|A\/C|CODE|IFSC|BRANCH)|STATE\s+BANK\s+CODE|BANK\s+CHARGES?)\b/i.test(line)) {
      continue
    }
    const candidate = cleanBankName(line)
    if (candidate) return finalBankName(candidate)
  }
  return null
}

function matchKnownBank(text) {
  const value = String(text || '')
  for (const [pattern, canonical] of BANK_NAME_PATTERNS) {
    if (pattern.test(value)) return canonical
  }
  return null
}

function extractMobile(text) {
  const lines = getLines(text)
  const labelPattern =
    /\b(?:MOBILE|MOB\.?|PHONE|PH\.?|CONTACT|CELL|TEL(?:EPHONE)?|WHATSAPP)\b|(?:मो\.?|मोबाइल|मोबाईल|फोन|संपर्क|दूरध्वनी|મોબાઇલ|મોબાઈલ|ફોન|મો\.?|మొబైల్|ఫోన్|మో\.?|மொபைல்|தொலைபேசி|கைபேசி|ಮೊಬೈಲ್|ಫೋನ್|ಮೊ\.?|মোবাইল|ফোন|ਮੋਬਾਈਲ|ਫੋਨ|മൊബൈൽ|ഫോൺ|മൊ\.?)/i
  const mobilePattern = /(?:\+?91[\s-]?)?([6-9]\d{4}[\s-]?\d{5})\b/
  for (let index = 0; index < lines.length; index += 1) {
    const line = lines[index]
    if (!labelPattern.test(line)) continue
    const match = line.match(mobilePattern)
    if (match) {
      const digits = match[1].replace(/\D/g, '')
      if (MOBILE_PATTERN.test(digits)) return digits
    }
    if (lines[index + 1]) {
      const nextMatch = lines[index + 1].match(mobilePattern)
      if (nextMatch) {
        const digits = nextMatch[1].replace(/\D/g, '')
        if (MOBILE_PATTERN.test(digits)) return digits
      }
    }
  }

  // Header phone numbers are often printed without a readable label (e.g.
  // "टी 9822510396 / 9595751106"). Pick the first standalone seller mobile
  // near the top while avoiding tax/account/invoice lines.
  for (let index = 0; index < Math.min(lines.length, 18); index += 1) {
    const line = lines[index]
    if (/\b(?:GSTIN|GST\s*NO|PAN\s*NO|IFSC|A\/C|ACCOUNT|INVOICE\s*NO|BILL\s*NO|DATE)\b/i.test(line)) {
      continue
    }
    if (/@|www\.|https?:/i.test(line)) continue
    for (const match of line.matchAll(/(?<!\d)(?:\+?91[\s-]?)?([6-9]\d{9})(?!\d)/g)) {
      const digits = match[1]
      if (MOBILE_PATTERN.test(digits)) return digits
    }
  }
  return null
}

function isPlausibleAddressText(value) {
  const text = String(value || '').trim()
  if (text.length < 5 || text.length > 300) return false
  const letters = (text.match(/[\p{L}\p{M}]/gu) || []).length
  const digits = (text.match(/\d/g) || []).length
  if (letters < 4) return false
  if (digits > letters * 1.5 + 2) return false
  return true
}

function cleanAddressLine(value) {
  let text = String(value || '')
    .replace(/\s+/g, ' ')
    .trim()
    .replace(/^[^\p{L}\p{N}]+/u, '')
    .replace(/^(?:[A-Za-z]{2,5}\s*[-–—:]\s*)(?=.*[\u0900-\u0DFF])/u, '')
  const tokens = text.split(' ').filter(Boolean)
  let start = 0
  // Remove short OCR artifacts before the first real address word, e.g.
  // "a [~ Nl Rangoli..." or "( Kathora...".
  while (start < tokens.length - 1) {
    const compact = tokens[start].replace(/[^\p{L}\p{M}\p{N}]/gu, '')
    if (!compact) {
      start += 1
      continue
    }
    if (/^\d+$/.test(compact)) break
    if ([...compact].length <= 2) {
      start += 1
      continue
    }
    break
  }
  text = tokens.slice(start).join(' ')
  text = text.replace(/\s+[\p{L}\p{M}]{1,2}[\u200c\u200d]?$/u, '')

  // OCR often merges right-hand invoice columns into the address line. Cut
  // dates and column labels such as "Dated", "Payment", "Delivery Note".
  const dateMatch = text.match(/\[?\b\d{1,2}[-/](?:[A-Za-z]{3,9}|\d{1,2})[-/]\d{2,4}\b\]?/)
  if (dateMatch && dateMatch.index > 0) text = text.slice(0, dateMatch.index)
  const partialDateMatch = text.match(/\s+[\[(|]?\s*\d{1,2}[-/][A-Za-z]{3,9}-/)
  if (partialDateMatch && partialDateMatch.index > 0) {
    text = text.slice(0, partialDateMatch.index)
  }
  const metaMatch = text.match(
    /\s+[\[(|]?\s*(?:Payment\b|Mode\b|Terms?\b|Delivery\s+Note\b|Dated\b|Date\b|Invoice\s*(?:No|Number)\b|Bill\s*(?:No|Number)\b|Buyer'?s?\s+Order\b|Reference\s+No\b|Dispatch\s+Doc\b|Destination\b|State\s+Name\b|GSTIN\b|GST\b|E-?Mail\b|UDYAM\b)/i,
  )
  if (metaMatch && metaMatch.index > 0) text = text.slice(0, metaMatch.index)
  text = text.replace(/\s+[A-Z]{2,}[\/#-]?\d{2,}[\/#\d-]*\s*$/, '')
  text = text.replace(/\bRaod\b/gi, 'Road')
  return text
    .replace(/^[\s,;:./\-–—[\]()]+/u, '')
    .replace(/[\s,;:./\-–—[\]]+$/u, '')
    .replace(/\s+/g, ' ')
    .trim()
}

function extractAddress(text) {
  const lines = getLines(text)
  const labelPattern =
    /\b(?:ADDRESS|ADDR\.?|ADD\.?|ADDRESS\s+LINE)\b\s*[:\-]?\s*(.*)$|(?:पत्ता|पता|पत्ताः|ॲड्रेस|एड्रेस)\s*[:\-]?\s*(.*)$|(?:સરનામું|સરનામુ|એડ્રેસ|చిరునామా|చిరునామ|முகவரி|விலாசம்|ವಿಳಾಸ|ಪತ್ತೆ|വിലാസം|ঠিকানা|ਪਤਾ)\s*[:\-]?\s*(.*)$/iu
  const stopPattern =
    /\b(?:GSTIN|GST\b|PAN\b|IFSC\b|MOBILE|PHONE|EMAIL|INVOICE|BILL\s*TO|SHIP\s*TO|ACCOUNT|BANK)\b|(?:जीएसटी|जीएसटीआयएन|पॅन|बँक|मोबाइल|मो\.?|फोन|ईमेल|बिल\s*नं|दिनांक|श्रीमान|श्रीमती|ग्राहक|आईटीसी|बिल\s*टू|इनव्हॉइस)/i
  const isStopLine = (line) =>
    stopPattern.test(line) || REGIONAL_ADDRESS_STOP_PATTERN.test(line)
  const buyerIndex = lines.findIndex((line, index) => isBuyerSectionLine(line, index))

  for (let index = 0; index < lines.length; index += 1) {
    const line = lines[index]
    if (buyerIndex >= 0 && index > buyerIndex) break
    const match = line.match(labelPattern)
    if (!match) continue
    const parts = []
    const first = trimLabelValue(match[1] ?? match[2] ?? match[3] ?? '')
    if (first) parts.push(first)
    if (parts.length === 0 && lines[index + 1] && !isStopLine(lines[index + 1])) {
      parts.push(lines[index + 1])
    }
    for (let offset = 1; offset <= 2 && parts.length > 0; offset += 1) {
      const next = lines[index + offset + (first ? 0 : 1)]
      if (!next || isStopLine(next) || next.length > 80 || /^\d{6,}$/.test(next)) break
      if (parts.join(' ').length + next.length > 300) break
      parts.push(next)
    }
    const value = parts.join(', ').replace(/\s+/g, ' ').trim()
    if (isPlausibleAddressText(value)) return value
  }

  // No explicit seller "Address" label: look for a clear street/location line
  // near the top of the bill before the buyer section (common in GST invoices).
  const sellerLimit = Math.min(buyerIndex >= 0 ? buyerIndex : 24, 28, lines.length)
  for (let index = 0; index < sellerLimit; index += 1) {
    const line = lines[index]
    if (!line || line.length < 8 || line.length > 180) continue
    if (VENDOR_STOP_LINE_PATTERN.test(line)) continue
    if (REGIONAL_INVOICE_WORD_PATTERN.test(line)) continue
    if (/@|www\.|https?:/i.test(line)) continue
    if (
      /\b(?:GSTIN|GST\b|PAN\b|IFSC\b|EMAIL|MOBILE|PHONE|INVOICE\s*(?:NO|NUMBER)|BILL\s*(?:NO|NUMBER))\b/i.test(
        line,
      )
    ) {
      continue
    }
    const upper = line.toUpperCase()
    const hasPincode = /\b\d{6}\b/.test(line)
    const addressish = looksLikeAddressLine(upper)
    if (!addressish && !hasPincode) continue
    // A header line like "Opp. Central Bank, Old Kalwan Road, Dindori,
    // Dist. Nashik" is a seller address, not a bank-details line.
    if (isStopLine(line) && !addressish) continue
    if (!/\d/.test(line) && !line.includes(',')) continue
    const candidate = cleanAddressLine(line)
    if (!isPlausibleAddressText(candidate)) continue

    // Append following street/city/pincode lines that belong to the same
    // seller address (e.g. "... Tirupati Nagar" + "Kathora Road Amravati 444604").
    const parts = [candidate]
    for (let offset = 1; offset <= 2 && index + offset < sellerLimit; offset += 1) {
      const nextLine = lines[index + offset]
      if (!nextLine || nextLine.length < 5 || nextLine.length > 180) break
      if (/@|www\.|https?:/i.test(nextLine)) break
      const nextClean = cleanAddressLine(nextLine)
      if (!isPlausibleAddressText(nextClean)) break
      const nextUpper = nextClean.toUpperCase()
      const nextHasPincode = /\b\d{6}\b/.test(nextClean)
      const nextAddressish = looksLikeAddressLine(nextUpper)
      if (!nextAddressish && !nextHasPincode) break
      if (
        /^\s*(?:GSTIN|GST\b|PAN\b|IFSC\b|EMAIL|MOBILE|PHONE|INVOICE|BILL\b)\b/i.test(
          nextClean,
        ) ||
        VENDOR_STOP_LINE_PATTERN.test(nextClean)
      ) {
        break
      }
      const joined = `${parts.join(', ')}, ${nextClean}`
      if (joined.length > 300) break
      parts.push(nextClean)
    }
    const value = parts.join(', ')
    if (isPlausibleAddressText(value)) return value
  }
  return null
}

function hasBusinessSuffix(value) {
  return (
    BUSINESS_SUFFIX_PATTERN.test(value) ||
    DEVANAGARI_BUSINESS_SUFFIX_PATTERN.test(value) ||
    REGIONAL_BUSINESS_SUFFIX_PATTERN.test(value)
  )
}

function looksLikeAddressLine(upper) {
  return (
    /\b(?:ROAD|RAOD|STREET|NAGAR|COLONY|LANE|PLOT|SECTOR|APARTMENTS?|APTS?|BUILDING|BLDG\.?|COMPLEX|PLAZA|TOWERS?|ENCLAVE|VIHAR|CHOWK|MARG|DISTRICT|DIST\.?|TALUKA|TAL\.?|PIN\s*CODE|PINCODE|PIN\s*NO|POST\b|P\.O\.|VILLAGE|VILL\.?|CITY\b|MAHARASHTRA|MADHYA\s+PRADESH|KARNATAKA|TELANGANA|ANDHRA\s+PRADESH|GUJARAT|INDIA\b)\b/.test(
      upper,
    ) || REGIONAL_ADDRESS_KEYWORD_PATTERN.test(upper)
  )
}

const VENDOR_OCR_WORD_FIXES = [
  [/कैटरिग|कॅटरिग/g, 'कॅटरिंग'],
  [/टेल्ट|टेन्ट/g, 'टेंट'],
  [/हाऊस/g, 'हाउस'],
]

function correctVendorOcrSpelling(value) {
  return VENDOR_OCR_WORD_FIXES.reduce(
    (result, [pattern, replacement]) => result.replace(pattern, replacement),
    value,
  )
}

function cleanVendorName(raw) {
  let value = String(raw || '').replace(/\s+/g, ' ').trim()
  value = value.replace(/^[^\p{L}\p{N}]+/u, '')
  // Drop short OCR artifacts before a title-cased business name, e.g.
  // "ad Shri Swami Samarth" or "र Printing Press".
  value = value
    .replace(/^[a-z]{1,2}\s+(?=[A-Z][a-z])/, '')
    .replace(/^[^\x00-\x7F]\s+(?=[A-Za-z])/, '')
  // OCR often prepends a small word from a logo/icon before an ALL-CAPS
  // business name, e.g. "On SHRI MULTY SERVICES".
  value = value.replace(
    /^(?:On|Or|In)\s+(?=[A-Z]{2,}(?:\s+[A-Z0-9&/.-]+)*\s+[A-Z]{2,})/,
    '',
  )
  value = value.replace(/^(?:M\/s\.?|MESSRS\.?)\s*/i, '')
  value = value
    .replace(
      /(?:\s+|\s*[\[(|]\s*)(?:TAX\s+|PROFORMA\s+|RETAIL\s+)?(?:INVOICE|BILL|QUOTATION|ESTIMATE|CASH\s+MEMO|DELIVERY\s+CHALLAN|GSTIN|UDYAM)\b.*$/i,
      '',
    )
    .replace(
      /\s+(?:मो\.?|मोबाइल|मोबाईल|फोन|संपर्क|mobile|mob\.?|phone|ph\.?)\s*[:.-]?\s*\+?91?\s*[6-9]\d{9}.*$/i,
      '',
    )
    .trim()
  return trimLabelValue(correctVendorOcrSpelling(value))
}

const OWN_COMPANY_PATTERN =
  /^\s*(?:I\s*2\s*V|1\s*2\s*4|I\s*2\s*4|1\s*2\s*V|I\s*Z\s*V|1\s*Z\s*V|12\s*4|12\s*V)\b/i

const GENERIC_VENDOR_WORDS = new Set([
  'and',
  'of',
  'the',
  'co',
  'pvt',
  'ltd',
  'private',
  'limited',
  'llp',
  'inc',
  'corp',
  'corporation',
])

function hasBrandWordOutsideSuffix(value) {
  return String(value || '')
    .split(/\s+/)
    .map((token) => token.replace(/[^\p{L}\p{N}]/gu, ''))
    .filter(Boolean)
    .some(
      (token) =>
        [...token].length >= 3 &&
        !GENERIC_VENDOR_WORDS.has(token.toLowerCase()) &&
        !hasBusinessSuffix(token),
    )
}

function isBuyerSectionLine(line, index = 0) {
  const text = String(line || '')
  return (
    /\b(?:BILL\s*TO|SHIP\s*TO|SHIPPED\s*TO|CONSIGNEE|RECEIVER|CUSTOMER(?:\s+NAME)?)\b|(?:श्रीमान|श्रीमती|ग्राहक|बिल\s*टू)/i.test(
      text,
    ) ||
    REGIONAL_BUYER_PATTERN.test(text) ||
    /\bBUYER\b(?!'s|\s+ORDER)/i.test(text) ||
    (index >= 2 && /^\s*(?:Name|Customer\s+Name|Party\s+Name|M\/s\.?)\s*[:\-]?\s+\S/i.test(text))
  )
}

function isValidVendorName(name) {
  if (!name) return false
  const length = [...name].length
  if (length < 3 || length > 90) return false
  const compact = name.replace(/[^\p{L}\p{M}]/gu, '')
  if ([...compact].length < 3) return false
  const words = name
    .split(/\s+/)
    .map((word) => word.replace(/[^\p{L}\p{M}]/gu, ''))
    .filter(Boolean)
  if (!words.some((word) => [...word].length >= 3)) return false
  if (new Set([...compact.toLowerCase()]).size < 2) return false
  if (compact.length / Math.max(1, length) < 0.4) return false
  if (/@|www\.|\.com|https?:/i.test(name)) return false
  if (/^[:\-–—.,\s]+$/.test(name)) return false
  if (VENDOR_STOP_LINE_PATTERN.test(name)) return false
  if (REGIONAL_INVOICE_WORD_PATTERN.test(name)) return false
  if (OWN_COMPANY_PATTERN.test(name)) return false
  return true
}

function extractVendorName(text) {
  const lines = getLines(text)
  const candidates = new Map()
  const buyerIndex = lines.findIndex((line, index) => isBuyerSectionLine(line, index))
  const add = (raw, score) => {
    const name = cleanVendorName(raw)
    if (!isValidVendorName(name)) return
    const key = name.toLowerCase()
    const previous = candidates.get(key)
    if (!previous || score > previous.score) {
      candidates.set(key, { name, score })
    }
  }

  lines.forEach((line, index) => {
    const explicit =
      line.match(
        /\b(?:VENDOR|SUPPLIER|SELLER|FIRM|COMPANY|BUSINESS)\s*(?:NAME)?\s*[:\-]\s*(.+)$/i,
      ) ||
      line.match(/^\s*(?:FROM|M\/S\.?|MESSRS\.?)\s*[:\-]\s*(.+)$/i) ||
      line.match(/^\s*(?:M\/S\.?|MESSRS\.?)\s+(.+)$/i)
    if (explicit) add(explicit[1], index <= 1 ? 170 : 145)

    // Seller signature blocks often survive OCR even when the top heading is
    // missed: "for MDP SERVICES AND TRADE LINKS".
    const signatureSeller = line.match(/^\s*(?:for|sold\s+by)\s+(.+)$/i)
    if (signatureSeller) {
      const signatureName = cleanVendorName(signatureSeller[1])
      if (
        signatureName &&
        (hasBusinessSuffix(signatureName) ||
          (signatureName.length >= 4 && signatureName === signatureName.toUpperCase()))
      ) {
        add(signatureName, 165)
      }
    }

    if (
      /^\s*(?:VENDOR\s*NAME|SUPPLIER\s*NAME|SELLER\s*NAME|NAME\s*OF\s*(?:VENDOR|SUPPLIER|SELLER|FIRM|COMPANY))\s*[:\-]?\s*$/i.test(
        line,
      ) &&
      lines[index + 1]
    ) {
      add(lines[index + 1], 155)
    }
  })

  const limit = Math.min(buyerIndex >= 0 ? buyerIndex : 14, 16)
  for (let index = 0; index < limit; index += 1) {
    const line = lines[index]
    if (!line || line.length < 3 || line.length > 90) continue
    const upper = line.toUpperCase()
    if (VENDOR_STOP_LINE_PATTERN.test(line)) continue
    if (OWN_COMPANY_PATTERN.test(line)) continue
    if (/^(?:TAX\s+)?INVOICE$/i.test(line)) continue
    if (REGIONAL_INVOICE_WORD_PATTERN.test(line)) continue
    if (/@|www\.|https?:/i.test(line)) continue
    if (/\b(?:GSTIN|GST\s*NO|PAN\s*NO|IFSC|A\/C\s*NO|ACCOUNT\s*NO|BANK\s*(?:NAME|DETAILS|A\/C)|ACCOUNT\s*NO|A\/C\s*NO)\b/i.test(line)) continue
    if (
      /\b(?:PIN\s*CODE|PINCODE)\b/i.test(upper) ||
      (/\d{6}\b/.test(line) && looksLikeAddressLine(upper))
    ) {
      continue
    }
    const hasPhone =
      /(?:\+?91[\s-]?)?[6-9]\d{9}(?:\D|$)/.test(line) ||
      /(?:मो\.?|मोबाइल|मोबाईल|फोन|mob\.?|mobile|phone)\.?\s*[:\-]?\s*\d{6,}/i.test(line)
    if (hasPhone && !hasBusinessSuffix(line)) continue
    if (
      !hasBusinessSuffix(line) &&
      /^(?:प्रो\.?|प्रोफेसर|श्रीमान|श्रीमती|मो\.?|जय\s+माता\s+दी)/i.test(line)
    ) {
      continue
    }
    if (/\bजय\s+माता\s+दी\b/.test(line) && !hasBusinessSuffix(line)) continue
    if (looksLikeAddressLine(upper) && !hasBusinessSuffix(upper)) continue

    // Business headings are often split across two printed lines, e.g.
    // "Shri Swami Samarth" + "Printing Press". Combine them so the real
    // business name outranks stray OCR text above the heading.
    const currentName = cleanVendorName(line)
    if (currentName && !hasBusinessSuffix(currentName) && lines[index + 1]) {
      const nextLine = lines[index + 1]
      const nextUpper = nextLine.toUpperCase()
      const nextHasPhone = /(?:\+?91[\s-]?)?[6-9]\d{9}(?:\D|$)/.test(nextLine)
      if (
        nextLine.length <= 60 &&
        !nextHasPhone &&
        !VENDOR_STOP_LINE_PATTERN.test(nextLine) &&
        !OWN_COMPANY_PATTERN.test(nextLine) &&
        !/@|www\.|https?:/i.test(nextLine) &&
        !(looksLikeAddressLine(nextUpper) && !hasBusinessSuffix(nextUpper))
      ) {
        const nextName = cleanVendorName(nextLine)
        if (
          nextName &&
          hasBusinessSuffix(nextName) &&
          !hasBrandWordOutsideSuffix(nextName)
        ) {
          const combined = cleanVendorName(`${currentName} ${nextName}`)
          if (isValidVendorName(combined)) {
            add(combined, Math.max(80, 96 - index * 2))
          }
        }
      }
    }

    let score = Math.max(6, 30 - index * 3)
    if (hasBusinessSuffix(line)) score += 45
    const wordCount = line.split(/\s+/).filter(Boolean).length
    if (wordCount >= 1 && wordCount <= 10) score += 5
    add(line, score)
  }

  const sorted = [...candidates.values()].sort((left, right) => right.score - left.score)
  return sorted[0]?.score >= 35 ? sorted[0].name : null
}

function extractServiceType(text) {
  for (const [pattern, value] of SERVICE_RULES) {
    if (pattern.test(text)) return value
  }
  return null
}

const NUMBER_WORDS = {
  zero: 0,
  one: 1,
  two: 2,
  three: 3,
  four: 4,
  five: 5,
  six: 6,
  seven: 7,
  eight: 8,
  nine: 9,
  ten: 10,
  eleven: 11,
  twelve: 12,
  thirteen: 13,
  fourteen: 14,
  fifteen: 15,
  sixteen: 16,
  seventeen: 17,
  eighteen: 18,
  nineteen: 19,
  twenty: 20,
  thirty: 30,
  forty: 40,
  fifty: 50,
  sixty: 60,
  seventy: 70,
  eighty: 80,
  ninety: 90,
}

const INDIC_NUMBER_WORDS = {
  शून्य: 0,
  एक: 1,
  दोन: 2,
  तीन: 3,
  चार: 4,
  पाच: 5,
  पांच: 5,
  सहा: 6,
  सात: 7,
  आठ: 8,
  नऊ: 9,
  नौ: 9,
  दहा: 10,
  अकरा: 11,
  बारा: 12,
  तेरा: 13,
  चौदा: 14,
  पंधरा: 15,
  सोळा: 16,
  सतरा: 17,
  अठरा: 18,
  एकोणीस: 19,
  वीस: 20,
  एकवीस: 21,
  बावीस: 22,
  तेवीस: 23,
  चोवीस: 24,
  पंचवीस: 25,
  सव्वीस: 26,
  सत्तावीस: 27,
  अठ्ठावीस: 28,
  एकोणतीस: 29,
  तीस: 30,
  एकतीस: 31,
  बत्तीस: 32,
  तेहतीस: 33,
  चौतीस: 34,
  पस्तीस: 35,
  छत्तीस: 36,
  सदतीस: 37,
  अडतीस: 38,
  एकोणचाळीस: 39,
  चाळीस: 40,
  पन्नास: 50,
  साठ: 60,
  सत्तर: 70,
  ऐंशी: 80,
  नव्वद: 90,
}

const KANNADA_NUMBER_WORDS = {
  ಸೊನ್ನೆ: 0,
  ಒಂದು: 1,
  ಎರಡು: 2,
  ಮೂರು: 3,
  ನಾಲ್ಕು: 4,
  ಐದು: 5,
  ಆರು: 6,
  ಏಳು: 7,
  ಎಂಟು: 8,
  ಒಂಬತ್ತು: 9,
  ಹತ್ತು: 10,
  ಹನ್ನೊಂದು: 11,
  ಹನ್ನೆರಡು: 12,
  ಹದಿಮೂರು: 13,
  ಹದಿನಾಲ್ಕು: 14,
  ಹದಿನೈದು: 15,
  ಹದಿನಾರು: 16,
  ಹದಿನೇಳು: 17,
  ಹದಿನೆಂಟು: 18,
  ಹತ್ತೊಂಬತ್ತು: 19,
  ಇಪ್ಪತ್ತು: 20,
  ಮೂವತ್ತು: 30,
  ನಲವತ್ತು: 40,
  ಐವತ್ತು: 50,
  ಅರವತ್ತು: 60,
  ಎಪ್ಪತ್ತು: 70,
  ಎಂಬತ್ತು: 80,
  ತೊಂಬತ್ತು: 90,
}

const TELUGU_NUMBER_WORDS = {
  సున్నా: 0,
  ఒకటి: 1,
  ఒక: 1,
  రెండు: 2,
  మూడు: 3,
  నాలుగు: 4,
  ఐదు: 5,
  ఆరు: 6,
  ఏడు: 7,
  ఎనిమిది: 8,
  తొమ్మిది: 9,
  పది: 10,
  పదకొండు: 11,
  పన్నెండు: 12,
  పదమూడు: 13,
  పద్నాలుగు: 14,
  పదిహేను: 15,
  పదహారు: 16,
  పదిహేడు: 17,
  పద్దెనిమిది: 18,
  పంతొమ్మిది: 19,
  ఇరవై: 20,
  ముప్పై: 30,
  నలభై: 40,
  యాభై: 50,
  అరవై: 60,
  డెబ్బై: 70,
  ఎనభై: 80,
  తొంభై: 90,
}

function parseIndianWordsAmount(text) {
  const tokens = String(text || '')
    .toLowerCase()
    .replace(/[^a-z\u0900-\u097F\u0C00-\u0CFF\s]/g, ' ')
    .split(/\s+/)
    .filter(Boolean)
  let total = 0
  let current = 0
  let seenNumber = false
  for (const token of tokens) {
    if (token === 'ನೂರು' || token === 'ನೂರ') {
      current = (current || 1) * 100
      seenNumber = true
      continue
    }
    if (token.endsWith('ನೂರ')) {
      const prefix = token.slice(0, -'ನೂರ'.length)
      const prefixValue = KANNADA_NUMBER_WORDS[prefix]
      if (prefixValue !== undefined) {
        current += prefixValue * 100
        seenNumber = true
        continue
      }
    }
    const wordValue =
      NUMBER_WORDS[token] ??
      INDIC_NUMBER_WORDS[token] ??
      KANNADA_NUMBER_WORDS[token] ??
      TELUGU_NUMBER_WORDS[token]
    if (wordValue !== undefined) {
      current += wordValue
      seenNumber = true
    } else if (
      ['hundred', 'शे', 'सौ', 'शंभर', 'शत', 'వంద', 'వందల', 'వందలు'].includes(token)
    ) {
      current = (current || 1) * 100
      seenNumber = true
    } else if (
      ['thousand', 'हजार', 'हज़ार', 'ಸಾವಿರ', 'ಸಾವಿರದ', 'వేల', 'వేయి'].includes(token)
    ) {
      total += (current || 1) * 1000
      current = 0
      seenNumber = true
    } else if (
      ['lakh', 'lac', 'lakhs', 'लाख', 'लक्ष', 'ಲಕ್ಷ', 'లక్ష', 'లక్షలు'].includes(token)
    ) {
      total += (current || 1) * 100000
      current = 0
      seenNumber = true
    } else if (
      ['crore', 'crores', 'कोटी', 'करोड', 'ಕೋಟಿ', 'కోటి', 'కోట్లు'].includes(token)
    ) {
      total += (current || 1) * 10000000
      current = 0
      seenNumber = true
    } else if (['only', 'फक्त', 'मात्र', 'एवढे'].includes(token) && seenNumber) {
      break
    }
  }
  const amount = total + current
  return seenNumber && Number.isFinite(amount) && amount > 0 ? amount : null
}

function parseAmountCandidates(text) {
  const cleaned = String(text || '')
    .replace(/(?:₹|¥|\$|rs\.?|inr)/gi, ' ')
  // OCR can insert spaces inside comma/decimal amounts such as
  // "1 69,920.00". Only collapse whitespace when the token is clearly one
  // formatted amount; never merge unrelated numbers like "400 708067".
  const normalizedText = cleaned
    .replace(/\d[\d, \t]*(?:\.\d{1,2})?/g, (match) => {
      if ((match.includes(',') || match.includes('.')) && /\d[ \t]+\d/.test(match)) {
        return match.replace(/[ \t]+/g, '')
      }
      return match
    })
    .replace(/\b\d{1,3}(?:[ \t]+\d{1,3})+(?:\.\d{1,2})?\b/g, (match) => {
      const groups = match.split(/[ \t]+/).filter(Boolean)
      if (groups.length >= 2 && groups.some((group) => group.replace(/[^\d]/g, '').length === 3)) {
        return match.replace(/[ \t]+/g, '')
      }
      return match
    })
  const candidates = []
  for (const match of normalizedText.matchAll(/\d[\d,]*(?:\.\d{1,2})?/g)) {
    const raw = match[0].trim()
    if (!raw) continue
    const normalized = raw.replace(/,/g, '')
    if (!/^\d+(?:\.\d{1,2})?$/.test(normalized)) continue
    if (normalized.replace('.', '').length > 14) continue
    const value = Number(normalized)
    if (!Number.isFinite(value) || value <= 0 || value > 1e12) continue
    candidates.push(value)
  }
  return candidates
}

function extractBillAmount(text) {
  const lines = getLines(text)
  const labelPatterns = [
    {
      pattern:
        /\b(?:grand\s*total|total\s*grand)\b|(?:एकूण\s*रक्कम|एकूण\s*रुपये|कुल\s*रक्कम|कुल\s*रकम|कुल\s*राशि|ग्रँड\s*टोटल|કુલ(?:\s*રકમ)?|મોટી\s*રકમ|మొత్తం(?:\s*ధర|\s*మొత్తం)?|గ్రాండ్\s*టోటల్|மொத்தம்(?:\s*தொகை)?|கிராண்ட்\s*டோட்டல்|ಒಟ್ಟು(?:\s*ಮೊತ್ತ)?|ಗ್ರ್ಯಾಂಡ್\s*ಟೋಟಲ್|মোট(?:\s*টাকা|\s*পরিমাণ)?|গ্র্যান্ড\s*টোটাল|ਕੁੱਲ(?:\s*ਰਕਮ)?|ਗ੍ਰੈਂਡ\s*ਟੋਟਲ|ആകെ(?:\s*തുക)?|മൊത്തം(?:\s*തുക)?|ഗ്രാൻഡ്\s*ടോട്ടൽ)/iu,
      score: 120,
      exclude: null,
    },
    {
      pattern:
        /\b(?:total\s*payable|net\s*payable|amount\s*payable|payable\s*amount|bill\s*total|invoice\s*total|net\s*amount|total\s*invoice\s*value|total\s*amount)\b|(?:देय\s*रक्कम|बिल\s*रक्कम|बिल\s*रकम|एकूण\s*देय|कुल\s*रक्कम|कुल\s*रकम|एकूण|ચૂકવવાપાત્ર|બિલ\s*રકમ|దేయాల్సిన|చెల్లించవలసిన|బిల్\s*మొత్తం|செலுத்த\s*வேண்டிய|பில்\s*தொகை|ಪಾವತಿಸಬೇಕಾದ|ಬಿಲ್\s*ಮೊತ್ತ|প্রদেয়|বিলের\s*পরিমাণ|ਦੇਣਦਾਰ|ਬਿੱਲ\s*ਰਕਮ|അടയ്ക്കേണ്ട|ബിൽ\s*തുക|നൽകേണ്ട\s*തുക)/iu,
      score: 105,
      exclude: null,
    },
    {
      pattern: /\b(?:total\s*amt|amount\s*total|total\s*value|balance\s*due)\b/i,
      score: 95,
      exclude: null,
    },
    {
      pattern: /\btotal\b/i,
      score: 65,
      exclude: /\btotal\s*(?:sale|taxable|qty|quantity|items?|discount|tax|gst|cgst|sgst|igst)\b/i,
    },
  ]

  const candidates = []
  for (let index = 0; index < lines.length; index += 1) {
    const line = lines[index]
    for (const { pattern, score, exclude } of labelPatterns) {
      if (exclude && exclude.test(line)) continue
      const match = line.match(pattern)
      if (!match) continue
      const tail = line.slice((match.index || 0) + match[0].length)
      let amounts = parseAmountCandidates(tail)
      let candidateScore = score
      if (amounts.length === 0) {
        const nextLine = lines[index + 1]
        if (nextLine && !/\b(?:gstin|gst\s*no|invoice\s*no|dated|date)\b/i.test(nextLine)) {
          amounts = parseAmountCandidates(nextLine)
          candidateScore -= 8
        }
      }
      if (amounts.length > 0) {
        const value = amounts[0]
        const afterLabel = line.slice(match.index || 0)
        const penalty = /\b(?:cgst|sgst|igst|taxable|tax\s*amount|discount)\b/i.test(afterLabel)
          ? 30
          : 0
        candidates.push({ value, score: candidateScore - penalty, index })
      }
      break
    }
  }

  // "Amount in words" is a reliable fallback when numeric total OCR fails.
  const wordsLinePattern =
    /\b(?:amount\s*in\s*words|rupees\s+in\s+words|in\s+words)\b|(?:रुपये|रुपए)\b|(?:अक्षरी|शब्दात)|(?:ರೂಪಾಯಿಗಳು|ರೂಪಾಯಿ|ಒಟ್ಟು)|(?:రూపాయలు|రూపాయి|మొత్తం)/i
  for (let index = 0; index < lines.length; index += 1) {
    const line = lines[index]
    if (!wordsLinePattern.test(line)) continue
    if (parseAmountCandidates(line).length > 0 && !/अक्षरी|शब्दात|in\s+words/i.test(line)) continue
    const words = line
      .replace(/^.*?\b(?:amount\s*in\s*words|rupees\s+in\s+words|in\s+words)\b\s*[:\-]?\s*/i, '')
      .replace(
        /^.*?(?:रुपये|रुपए|ರೂಪಾಯಿಗಳು|ರೂಪಾಯಿ|ಒಟ್ಟು|రూపాయలు|రూపాయి|మొత్తం)\s*/i,
        '',
      )
    const amount = parseIndianWordsAmount(words)
    if (amount) candidates.push({ value: amount, score: 70, index })
  }

  // Do not guess from an unlabeled standalone number: handwritten item
  // calculations can be misread as huge totals (e.g. "400 708067"). When no
  // labeled total or words are readable, leave the amount blank for manual entry.

  if (candidates.length === 0) return null
  candidates.sort((left, right) =>
    right.score - left.score ||
    right.index - left.index)
  const best = Math.round(candidates[0].value * 100) / 100
  return best > 0 ? best : null
}

/**
 * Extract validated vendor fields from OCR/PDF/DOCX text.
 * Returns only fields that were found.
 */
export function extractVendorFields(rawText, options = {}) {
  const text = normalizeText(rawText)
  if (!text) return {}
  const vendorText = normalizeText(options.vendorText || rawText)
  const addressText = normalizeText(options.addressText || rawText)
  const fields = {}

  const gstNumber = pickGstNumber(text)
  if (gstNumber) fields.gstNumber = gstNumber

  let panNumber = null
  if (gstNumber) {
    const derivedPan = gstNumber.slice(2, 12)
    if (PAN_PATTERN.test(derivedPan)) panNumber = derivedPan
  }
  if (!panNumber) panNumber = pickPanNumber(text)
  if (panNumber) fields.panNumber = panNumber

  const preliminaryBankName = extractBankName(text, null)
  const ifscCode = pickIfscCode(text, preliminaryBankName)
  if (ifscCode) fields.ifscCode = ifscCode

  const bankName = preliminaryBankName || extractBankName(text, ifscCode)
  if (bankName) fields.bankName = bankName

  const bankAccountNumber = extractBankAccount(text, ifscCode)
  if (bankAccountNumber) fields.bankAccountNumber = bankAccountNumber

  const vendorName =
    extractVendorName(vendorText) ||
    (vendorText !== text ? extractVendorName(text) : null)
  if (vendorName) fields.vendorName = vendorName

  const mobile = extractMobile(text)
  if (mobile) fields.mobile = mobile

  const address =
    extractAddress(addressText) ||
    (addressText !== text ? extractAddress(text) : null)
  if (address) fields.address = address

  const serviceType = extractServiceType(text)
  if (serviceType) fields.serviceType = serviceType

  const billAmount = extractBillAmount(text)
  if (billAmount) fields.billAmount = String(billAmount)

  return fields
}

/* --------------------------------------------------------------------------
 * Canvas preparation and OCR worker management
 * -------------------------------------------------------------------------- */

function makeCanvas(width, height) {
  const canvas = document.createElement('canvas')
  canvas.width = Math.max(1, Math.round(width))
  canvas.height = Math.max(1, Math.round(height))
  return canvas
}

function assetUrl(path) {
  return new URL(`/${path}`, window.location.href).href
}

async function loadImageSource(blob) {
  if (typeof createImageBitmap === 'function') {
    try {
      return await createImageBitmap(blob)
    } catch {
      // fall back to an <img> element below
    }
  }
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(blob)
    const image = new Image()
    image.onload = () => {
      URL.revokeObjectURL(url)
      resolve(image)
    }
    image.onerror = () => {
      URL.revokeObjectURL(url)
      reject(new Error('The image could not be opened.'))
    }
    image.src = url
  })
}

function histogramPercentile(histogram, total, ratio) {
  const target = Math.max(0, Math.min(total - 1, Math.floor(total * ratio)))
  let accumulated = 0
  for (let value = 0; value < 256; value += 1) {
    accumulated += histogram[value]
    if (accumulated >= target) return value
  }
  return 255
}

function enhanceCanvas(sourceCanvas) {
  const width = sourceCanvas.width
  const height = sourceCanvas.height
  const output = makeCanvas(width, height)
  const sourceCtx = sourceCanvas.getContext('2d', { willReadFrequently: true })
  const sourceData = sourceCtx.getImageData(0, 0, width, height)
  const data = sourceData.data
  const total = width * height
  const grays = new Uint8Array(total)
  const histogram = new Uint32Array(256)

  for (let index = 0, pixel = 0; index < data.length; index += 4, pixel += 1) {
    const gray = Math.round(
      data[index] * 0.299 + data[index + 1] * 0.587 + data[index + 2] * 0.114,
    )
    grays[pixel] = gray
    histogram[gray] += 1
  }

  let low = histogramPercentile(histogram, total, 0.004)
  let high = histogramPercentile(histogram, total, 0.997)
  if (low > high) [low, high] = [high, low]
  if (high - low < 45) {
    low = 0
    high = 255
  }

  const span = Math.max(1, high - low)
  const outputCtx = output.getContext('2d', { willReadFrequently: true })
  const outputImage = outputCtx.createImageData(width, height)
  const out = outputImage.data
  for (let pixel = 0, index = 0; pixel < total; pixel += 1, index += 4) {
    let value = Math.round(((grays[pixel] - low) * 255) / span)
    value = Math.max(0, Math.min(255, value))
    if (value > 244) value = 255
    out[index] = value
    out[index + 1] = value
    out[index + 2] = value
    out[index + 3] = 255
  }
  outputCtx.putImageData(outputImage, 0, 0)
  return output
}

function binaryCanvas(sourceCanvas) {
  const width = sourceCanvas.width
  const height = sourceCanvas.height
  const sourceCtx = sourceCanvas.getContext('2d', { willReadFrequently: true })
  const sourceData = sourceCtx.getImageData(0, 0, width, height)
  const data = sourceData.data
  const total = width * height
  const grays = new Uint8Array(total)
  const histogram = new Uint32Array(256)

  for (let index = 0, pixel = 0; index < data.length; index += 4, pixel += 1) {
    const gray = Math.round(
      data[index] * 0.299 + data[index + 1] * 0.587 + data[index + 2] * 0.114,
    )
    grays[pixel] = gray
    histogram[gray] += 1
  }

  let sum = 0
  for (let value = 0; value < 256; value += 1) sum += value * histogram[value]
  let sumBackground = 0
  let weightBackground = 0
  let threshold = 128
  let bestVariance = -1
  for (let value = 0; value < 256; value += 1) {
    weightBackground += histogram[value]
    if (weightBackground === 0) continue
    const weightForeground = total - weightBackground
    if (weightForeground === 0) break
    sumBackground += value * histogram[value]
    const meanBackground = sumBackground / weightBackground
    const meanForeground = (sum - sumBackground) / weightForeground
    const diff = meanBackground - meanForeground
    const variance = weightBackground * weightForeground * diff * diff
    if (variance > bestVariance) {
      bestVariance = variance
      threshold = value
    }
  }
  threshold = Math.max(80, Math.min(220, threshold))

  const output = makeCanvas(width, height)
  const outputCtx = output.getContext('2d', { willReadFrequently: true })
  const outputImage = outputCtx.createImageData(width, height)
  const out = outputImage.data
  for (let pixel = 0, index = 0; pixel < total; pixel += 1, index += 4) {
    const value = grays[pixel] > threshold ? 255 : 0
    out[index] = value
    out[index + 1] = value
    out[index + 2] = value
    out[index + 3] = 255
  }
  outputCtx.putImageData(outputImage, 0, 0)
  return output
}

async function prepareImageSource(blob) {
  const bitmap = await loadImageSource(blob)
  const sourceWidth = bitmap.width || bitmap.naturalWidth || 0
  const sourceHeight = bitmap.height || bitmap.naturalHeight || 0
  if (!sourceWidth || !sourceHeight) throw new Error('The image has no readable dimensions.')

  const maxSide = Math.max(sourceWidth, sourceHeight)
  let scale = 1
  if (maxSide < 1900) scale = Math.min(3, 1900 / maxSide)
  else if (maxSide > 3200) scale = 3200 / maxSide

  const width = Math.max(1, Math.round(sourceWidth * scale))
  const height = Math.max(1, Math.round(sourceHeight * scale))
  const canvas = makeCanvas(width, height)
  const ctx = canvas.getContext('2d', { willReadFrequently: true })
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, width, height)
  ctx.imageSmoothingEnabled = true
  ctx.imageSmoothingQuality = 'high'
  ctx.drawImage(bitmap, 0, 0, width, height)
  if (typeof bitmap.close === 'function') bitmap.close()
  return { original: canvas, enhanced: enhanceCanvas(canvas) }
}

function rotateCanvas(sourceCanvas, degrees) {
  const radians = (degrees * Math.PI) / 180
  const swaps = Math.abs(degrees) % 180 === 90
  const width = swaps ? sourceCanvas.height : sourceCanvas.width
  const height = swaps ? sourceCanvas.width : sourceCanvas.height
  const canvas = makeCanvas(width, height)
  const ctx = canvas.getContext('2d')
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, width, height)
  ctx.translate(width / 2, height / 2)
  ctx.rotate(radians)
  ctx.drawImage(sourceCanvas, -sourceCanvas.width / 2, -sourceCanvas.height / 2)
  return canvas
}

let ocrWorkerPromise = null
let loadedOcrLanguages = ''
let activeOcrLogger = () => {}

async function getOcrWorker() {
  if (!ocrWorkerPromise) {
    ocrWorkerPromise = (async () => {
      const module = await import('tesseract.js')
      const tesseract = module.default || module
      const languageKey = PRIMARY_LANGUAGES.join('+')
      const worker = await tesseract.createWorker(languageKey, 1, {
        workerPath: assetUrl('ocr/worker.min.js'),
        corePath: assetUrl('ocr/core'),
        langPath: assetUrl('ocr/lang'),
        workerBlobURL: false,
        logger: (message) => activeOcrLogger(message),
      })
      loadedOcrLanguages = languageKey
      return worker
    })().catch((error) => {
      ocrWorkerPromise = null
      loadedOcrLanguages = ''
      throw error
    })
  }
  return ocrWorkerPromise
}

function statusLabel(status) {
  const value = String(status || '').toLowerCase()
  if (value.includes('loading language')) return 'Loading language data'
  if (value.includes('loading tesseract core')) return 'Starting text reader'
  if (value.includes('initializing')) return 'Preparing text reader'
  if (value.includes('recognizing')) return 'Reading bill text'
  if (value.includes('opening')) return 'Opening file'
  return status ? status.charAt(0).toUpperCase() + status.slice(1) : 'Reading bill'
}

async function recognizeCanvas(canvas, languages, onProgress, labelPrefix = '') {
  const worker = await getOcrWorker()
  const languageKey = languages.join('+')
  if (loadedOcrLanguages !== languageKey) {
    onProgress({ label: `${labelPrefix}Loading language data`, percent: null })
    await worker.reinitialize(languageKey, 1)
    loadedOcrLanguages = languageKey
  }
  activeOcrLogger = (message) => {
    if (!message) return
    const percent =
      typeof message.progress === 'number'
        ? Math.max(0, Math.min(100, Math.round(message.progress * 100)))
        : null
    onProgress({ label: `${labelPrefix}${statusLabel(message.status)}`, percent })
  }
  try {
    onProgress({ label: `${labelPrefix}Reading bill text`, percent: null })
    const result = await worker.recognize(
      canvas,
      { rotateAuto: true },
      { text: true, blocks: true },
    )
    const lines = []
    const blocks = result?.data?.blocks || []
    for (const block of blocks) {
      for (const paragraph of block.paragraphs || []) {
        for (const line of paragraph.lines || []) {
          const text = String(line.text || '').replace(/\s+/g, ' ').trim()
          if (!text) continue
          lines.push({
            text,
            confidence: Number(line.confidence) || 0,
            bbox: line.bbox || null,
          })
        }
      }
    }
    const text = String(result?.data?.text || '')
    return {
      text,
      filteredText: filteredTextFromOcrLines(lines, text),
      confidence: Number(result?.data?.confidence) || 0,
      lines,
    }
  } finally {
    activeOcrLogger = () => {}
  }
}

const OCR_LINE_MIN_CONFIDENCE = 40

function filteredTextFromOcrLines(lines, fallbackText = '') {
  if (!Array.isArray(lines) || lines.length === 0) return fallbackText
  const kept = lines
    .filter(
      (line) =>
        line &&
        Number(line.confidence) >= OCR_LINE_MIN_CONFIDENCE &&
        meaningfulLength(line.text) >= 2,
    )
    .map((line) => line.text)
  return kept.length > 0 ? normalizeText(kept.join('\n')) : fallbackText
}

function fieldTextOptions(text, filteredText) {
  const filtered = normalizeText(filteredText || '')
  if (!filtered || filtered === text) return {}
  return { vendorText: filtered, addressText: filtered }
}

function fieldsFromOcrResult(result) {
  return extractVendorFields(
    result.text,
    fieldTextOptions(result.text, result.filteredText),
  )
}

const CORE_FIELDS = ['gstNumber', 'panNumber', 'ifscCode', 'bankAccountNumber', 'bankName']

function coreFieldCount(fields) {
  return CORE_FIELDS.filter((key) => fields?.[key]).length
}

function ocrQuality(result) {
  const fields = fieldsFromOcrResult(result)
  const secondary = ['mobile', 'address', 'serviceType'].filter((key) => fields[key]).length
  return (
    coreFieldCount(fields) * 18 +
    (fields.vendorName ? 16 : 0) +
    secondary * 2 +
    (Number(result.confidence) || 0) * 0.25 +
    Math.min(8, meaningfulLength(result.text) / 60)
  )
}

function fallbackFieldQuality(fields, confidence) {
  return (
    coreFieldCount(fields) * 20 +
    (fields.vendorName ? 18 : 0) +
    (fields.mobile ? 4 : 0) +
    (fields.address ? 5 : 0) +
    (fields.billAmount ? 4 : 0) +
    (fields.serviceType ? 2 : 0) +
    (Number(confidence) || 0) * 0.25
  )
}

function ocrNeedsRecovery(result) {
  const fields = fieldsFromOcrResult(result)
  const core = coreFieldCount(fields)
  const confidence = Number(result.confidence) || 0
  // If the page already gives a usable vendor name with an address, mobile,
  // GST or amount, it is readable and upright; avoid unnecessary alternate
  // passes that slow down detection and can replace good fields with noise.
  if (core >= 3) return false
  const readableIdentity =
    Boolean(fields.vendorName) &&
    (Boolean(fields.address) ||
      Boolean(fields.mobile) ||
      Boolean(fields.gstNumber) ||
      Boolean(fields.billAmount))
  if (readableIdentity) return false
  return !fields.vendorName || core < 2 || confidence < 50
}

async function recognizeSource(source, languages, onProgress, labelPrefix, allowRecovery) {
  let best = await recognizeCanvas(source.enhanced, languages, onProgress, labelPrefix)
  let bestQuality = ocrQuality(best)

  if (!allowRecovery || !ocrNeedsRecovery(best)) return best

  onProgress({ label: `${labelPrefix}Enhancing contrast`, percent: null })
  const binary = binaryCanvas(source.original)
  const alternate = await recognizeCanvas(binary, languages, onProgress, labelPrefix)
  const alternateQuality = ocrQuality(alternate)
  if (alternateQuality > bestQuality) {
    best = alternate
    bestQuality = alternateQuality
  }

  if (ocrNeedsRecovery(best) || coreFieldCount(fieldsFromOcrResult(best)) < 3) {
    for (const degrees of [90, 270, 180]) {
      onProgress({ label: `${labelPrefix}Checking rotated page`, percent: null })
      const rotated = rotateCanvas(source.enhanced, degrees)
      const attempt = await recognizeCanvas(rotated, languages, onProgress, labelPrefix)
      const attemptQuality = ocrQuality(attempt)
      if (attemptQuality > bestQuality) {
        best = attempt
        bestQuality = attemptQuality
      }
      if (
        !ocrNeedsRecovery(best) &&
        coreFieldCount(fieldsFromOcrResult(best)) >= 3
      ) {
        break
      }
    }
  }
  return best
}

/* --------------------------------------------------------------------------
 * PDF and DOCX readers
 * -------------------------------------------------------------------------- */

function textFromPdfItems(items) {
  const rows = []
  ;(items || []).forEach((item) => {
    if (!item?.str || !String(item.str).trim()) return
    const x = Number(item.transform?.[4]) || 0
    const y = Number(item.transform?.[5]) || 0
    let row = rows.find((candidate) => Math.abs(candidate.y - y) < 3)
    if (!row) {
      row = { y, items: [] }
      rows.push(row)
    }
    row.items.push({ x, text: String(item.str) })
  })
  return rows
    .sort((left, right) => right.y - left.y)
    .map((row) =>
      row.items
        .sort((left, right) => left.x - right.x)
        .map((item) => item.text)
        .join(' ')
        .replace(/\s+/g, ' ')
        .trim(),
    )
    .filter(Boolean)
    .join('\n')
}

async function loadPdfJs() {
  const module = await import('pdfjs-dist/build/pdf.mjs')
  const pdfjs = module.default || module
  if (pdfjs.GlobalWorkerOptions) {
    pdfjs.GlobalWorkerOptions.workerSrc = assetUrl('pdfjs/pdf.worker.min.mjs')
  }
  return pdfjs
}

async function readPdfFile(file, onProgress) {
  onProgress({ label: 'Opening PDF', percent: null })
  const pdfjs = await loadPdfJs()
  const data = new Uint8Array(await file.arrayBuffer())
  const loadingTask = pdfjs.getDocument({ data, isEvalSupported: false })
  const pdf = await loadingTask.promise
  try {
    const pageLimit = Math.min(pdf.numPages, 5)
    const textParts = []
    for (let pageNumber = 1; pageNumber <= pageLimit; pageNumber += 1) {
      onProgress({
        label: `Reading PDF page ${pageNumber}`,
        percent: Math.round(((pageNumber - 1) / pageLimit) * 15),
      })
      const page = await pdf.getPage(pageNumber)
      const content = await page.getTextContent()
      textParts.push(textFromPdfItems(content.items))
    }
    const text = normalizeText(textParts.join('\n'))
    const fields = extractVendorFields(text)
    const coreCount = ['gstNumber', 'panNumber', 'ifscCode', 'bankAccountNumber', 'bankName'].filter(
      (key) => fields[key],
    ).length
    const needOcr = coreCount < 3 || meaningfulLength(text) < 80

    const sources = []
    if (needOcr) {
      const renderPages = Math.min(pdf.numPages, 3)
      for (let pageNumber = 1; pageNumber <= renderPages; pageNumber += 1) {
        onProgress({
          label: `Preparing PDF page ${pageNumber}`,
          percent: 15 + Math.round(((pageNumber - 1) / renderPages) * 10),
        })
        const page = await pdf.getPage(pageNumber)
        const baseViewport = page.getViewport({ scale: 1 })
        let scale = Math.min(3.2, Math.max(1.6, 2000 / Math.max(1, baseViewport.width)))
        if (baseViewport.width * scale > 3000) scale = 3000 / baseViewport.width
        const viewport = page.getViewport({ scale })
        const canvas = makeCanvas(viewport.width, viewport.height)
        await page.render({
          canvas,
          viewport,
          intent: 'display',
          background: '#ffffff',
        }).promise
        sources.push({ original: canvas, enhanced: enhanceCanvas(canvas) })
      }
    }
    return { text, sources }
  } finally {
    try {
      if (typeof loadingTask.destroy === 'function') await loadingTask.destroy()
      else if (typeof pdf.destroy === 'function') await pdf.destroy()
    } catch {
      // The document is already closed in some pdf.js builds.
    }
  }
}

async function readDocxFile(file, onProgress) {
  onProgress({ label: 'Opening Word document', percent: null })
  const module = await import('mammoth/mammoth.browser.min.js')
  const mammoth = module.default || module
  const arrayBuffer = await file.arrayBuffer()
  let text = ''
  try {
    const result = await mammoth.extractRawText({ arrayBuffer })
    text = normalizeText(result?.value || '')
  } catch {
    text = ''
  }
  const fields = extractVendorFields(text)
  const coreCount = ['gstNumber', 'panNumber', 'ifscCode', 'bankAccountNumber', 'bankName'].filter(
    (key) => fields[key],
  ).length
  const sources = []
  if (coreCount < 3 || meaningfulLength(text) < 80) {
    onProgress({ label: 'Checking embedded images', percent: 10 })
    try {
      const moduleZip = await import('jszip')
      const JSZip = moduleZip.default || moduleZip
      const zip = await JSZip.loadAsync(arrayBuffer)
      const media = Object.keys(zip.files)
        .filter(
          (name) =>
            /^word\/media\//i.test(name) &&
            /\.(?:png|jpe?g|webp|bmp|gif)$/i.test(name) &&
            !zip.files[name].dir,
        )
        .sort()
        .slice(0, 4)
      for (const name of media) {
        try {
          const imageBlob = await zip.files[name].async('blob')
          const source = await prepareImageSource(imageBlob)
          sources.push(source)
        } catch {
          // Skip unsupported embedded objects.
        }
      }
    } catch {
      // A malformed or encrypted zip simply yields the readable text above.
    }
  }
  return { text, sources }
}

function extractReadableChunks(decoded) {
  return String(decoded || '')
    .split(/[\u0000-\u0008\u000b\u000c\u000e-\u001f\ufffd]+/)
    .map((chunk) =>
      chunk
        .replace(/[^\p{L}\p{M}\p{N}\s.,:;()&/+\-–—%₹'"@#]/gu, ' ')
        .replace(/\s+/g, ' ')
        .trim(),
    )
    .filter(
      (chunk) =>
        chunk.length >= 3 &&
        chunk.length <= 260 &&
        /[\p{L}]{2,}/u.test(chunk) &&
        meaningfulLength(chunk) >= 3,
    )
}

async function readDocFile(file, onProgress) {
  onProgress({ label: 'Opening Word document', percent: null })
  const buffer = await file.arrayBuffer()
  const bytes = new Uint8Array(buffer)
  // Some files use a .doc extension for HTML exports.
  try {
    const raw = new TextDecoder('utf-8', { fatal: false }).decode(bytes)
    if (/<html|<body|<table\b|<p\b|<div\b/i.test(raw)) {
      const stripped = raw
        .replace(/<script[\s\S]*?<\/script>/gi, ' ')
        .replace(/<style[\s\S]*?<\/style>/gi, ' ')
        .replace(/<br\s*\/?>/gi, '\n')
        .replace(/<\/(?:p|div|tr|li|h[1-6]|table|section|article)>/gi, '\n')
        .replace(/<[^>]+>/g, ' ')
      return { text: normalizeText(stripped), sources: [] }
    }
  } catch {
    // Fall through to binary Word text extraction.
  }
  let text = ''
  try {
    const utf16 = new TextDecoder('utf-16le', { fatal: false }).decode(bytes)
    text = extractReadableChunks(utf16).join('\n')
  } catch {
    text = ''
  }
  try {
    const latin = new TextDecoder('windows-1252', { fatal: false }).decode(bytes)
    const latinText = extractReadableChunks(latin).join('\n')
    if (meaningfulLength(latinText) > meaningfulLength(text)) text = latinText
  } catch {
    // The UTF-16 extraction above remains available.
  }
  return { text: normalizeText(text), sources: [] }
}

async function readImageFile(file, onProgress) {
  onProgress({ label: 'Preparing image', percent: null })
  const source = await prepareImageSource(file)
  return { text: '', sources: [source] }
}

function mergeFieldSets(primary, fallback) {
  const merged = { ...primary }
  Object.entries(fallback).forEach(([key, value]) => {
    if (!merged[key] && value) merged[key] = value
  })
  return merged
}

function buildNeedsReview(fields, confidence) {
  const review = []
  const score = Number(confidence)
  if (!Number.isFinite(score) || score <= 0) return review
  if (score < 52) {
    if (fields.vendorName) review.push('vendorName')
    if (fields.address) review.push('address')
    if (fields.suppliesText) review.push('suppliesText')
  }
  if (score < 45 && fields.billAmount) review.push('billAmount')
  return review
}

function finalizeExtractedBill(
  fields,
  { contentText = '', rawText = '', usedOcr = false, confidence = null, languageHint = '' },
) {
  const sourceText = normalizeSourceText(contentText || rawText)
  const detected = detectLanguage(sourceText)
  if (languageHint && languageHint !== 'Devanagari' && detected.code === 'en') {
    detected.label = languageHint
  }
  const { fields: translatedFields, items, documentInfo } = translateExtractedFields(
    fields,
    { text: sourceText, rawText, detectedLanguage: detected },
  )
  const numericConfidence = Number(confidence)
  return {
    fields: translatedFields,
    text: rawText,
    usedOcr,
    confidence: usedOcr && Number.isFinite(numericConfidence) ? Math.round(numericConfidence) : null,
    detectedLanguage: documentInfo.detectedLanguage || detected,
    items,
    documentInfo,
    needsReview: usedOcr ? buildNeedsReview(translatedFields, numericConfidence) : [],
  }
}

/**
 * Read a vendor bill file and return extracted fields.
 *
 * @param {File} file
 * @param {(progress: {label: string, percent: number|null}) => void} onProgress
 * @returns {Promise<{fields: object, text: string, usedOcr: boolean}>}
 */
export async function readVendorBill(file, onProgress = () => {}) {
  if (!file) throw new Error('Please choose a bill file.')
  if (file.size === 0) throw new Error('The selected file is empty.')
  if (file.size > 25 * 1024 * 1024) {
    throw new Error('The file is larger than 25 MB. Upload a smaller bill.')
  }

  const extension = String(file.name || '')
    .toLowerCase()
    .split('.')
    .pop()
  const mimeType = String(file.type || '').toLowerCase()
  if (!SUPPORTED_EXTENSIONS.includes(extension) && !mimeType.startsWith('image/') && mimeType !== 'application/pdf') {
    throw new Error('Upload a PDF, photo (JPG, PNG, WEBP, BMP) or Word document (.doc, .docx) bill.')
  }

  let extracted
  if (extension === 'pdf' || mimeType === 'application/pdf') {
    extracted = await readPdfFile(file, onProgress)
  } else if (extension === 'doc' || mimeType === 'application/msword') {
    extracted = await readDocFile(file, onProgress)
  } else if (
    extension === 'docx' ||
    mimeType.includes('wordprocessingml') ||
    mimeType === 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
  ) {
    extracted = await readDocxFile(file, onProgress)
  } else {
    extracted = await readImageFile(file, onProgress)
  }

  const baseText = extracted.text || ''
  const sources = extracted.sources || []
  const baseFields = extractVendorFields(baseText)
  const isStructuredText = Boolean(baseText) && sources.length === 0
  if (isStructuredText) {
    const coreCount = ['gstNumber', 'panNumber', 'ifscCode', 'bankAccountNumber', 'bankName'].filter(
      (key) => baseFields[key],
    ).length
    if (coreCount >= 3) {
      onProgress({ label: 'Translating details to English', percent: 96 })
      onProgress({ label: 'Vendor details found', percent: 100 })
      return finalizeExtractedBill(baseFields, {
        contentText: baseText,
        rawText: baseText,
        usedOcr: false,
      })
    }
  }

  if (sources.length === 0) {
    onProgress({ label: 'Translating details to English', percent: 94 })
    onProgress({ label: 'Reading finished', percent: 100 })
    return finalizeExtractedBill(baseFields, {
      contentText: baseText,
      rawText: baseText,
      usedOcr: false,
    })
  }

  const ocrSources = sources.slice(0, 3)
  let primaryOcrText = ''
  let primaryFilteredText = ''
  const primaryConfidences = []
  for (let index = 0; index < ocrSources.length; index += 1) {
    const prefix = ocrSources.length > 1 ? `Page ${index + 1}: ` : ''
    const result = await recognizeSource(
      ocrSources[index],
      PRIMARY_LANGUAGES,
      onProgress,
      prefix,
      index === 0,
    )
    if (result.text.trim()) {
      primaryOcrText += `${primaryOcrText ? '\n' : ''}${result.text}`
      const filtered = result.filteredText || result.text
      primaryFilteredText += `${primaryFilteredText ? '\n' : ''}${filtered}`
      primaryConfidences.push(Number(result.confidence) || 0)
    }
  }
  const primaryConfidence = primaryConfidences.length
    ? primaryConfidences.reduce((sum, value) => sum + value, 0) / primaryConfidences.length
    : 0

  const combinedPrimaryText = normalizeText([baseText, primaryOcrText].filter(Boolean).join('\n'))
  const combinedPrimaryFilteredText = normalizeText(
    [baseText, primaryFilteredText].filter(Boolean).join('\n'),
  )
  const primaryFields = extractVendorFields(
    combinedPrimaryText,
    fieldTextOptions(combinedPrimaryText, combinedPrimaryFilteredText),
  )
  const primaryCoreCount = coreFieldCount(primaryFields)

  let finalFields = primaryFields
  let finalText = combinedPrimaryText
  let finalContentText = normalizeText(
    [baseText, primaryFilteredText || primaryOcrText].filter(Boolean).join('\n'),
  )
  let finalLanguageHint = ''

  const hasUnsupportedScript = /[\u0980-\u09ff\u0a00-\u0a7f\u0a80-\u0aff\u0b80-\u0bff\u0c00-\u0c7f\u0c80-\u0cff\u0d00-\u0d7f]/.test(
    primaryOcrText,
  )
  const hasIndicScript = /[\u0900-\u097f\u0980-\u09ff\u0a00-\u0a7f\u0a80-\u0aff\u0b80-\u0bff\u0c00-\u0c7f\u0c80-\u0cff\u0d00-\u0d7f]/.test(
    primaryOcrText,
  )
  const primaryEvidence = [
    Boolean(primaryFields.address),
    Boolean(primaryFields.mobile),
    primaryCoreCount >= 2,
    Boolean(primaryFields.serviceType),
    Boolean(primaryFields.billAmount),
  ].filter(Boolean).length
  const primaryLooksComplete =
    Boolean(primaryFields.vendorName) && primaryEvidence >= 2
  const needsFallback =
    meaningfulLength(primaryOcrText) > 5 &&
    (hasUnsupportedScript ||
      primaryConfidence < 55 ||
      (!primaryLooksComplete &&
        (primaryCoreCount < 3 ||
          primaryConfidence < 60 ||
          (!primaryFields.vendorName && (hasIndicScript || primaryConfidence < 70)))))

  if (needsFallback) {
    let fallbackText = ''
    let fallbackFilteredText = ''
    let fallbackFields = {}
    let fallbackConfidence = 0
    let fallbackGroup = null
    let fallbackQuality = -1

    // Primary OCR can read a noisy English/Marathi mix as symbols on
    // handwritten Marathi bills. Try a focused Devanagari pass with a binary
    // image before trying unrelated script groups.
    if (!primaryFields.vendorName || (hasIndicScript && !primaryLooksComplete)) {
      const pageTexts = []
      const pageFilteredTexts = []
      const pageConfidences = []
      for (let index = 0; index < Math.min(ocrSources.length, 3); index += 1) {
        const prefix =
          (ocrSources.length > 1 ? `Page ${index + 1}: ` : '') +
          'Devanagari script: '
        const result = await recognizeCanvas(
          binaryCanvas(ocrSources[index].original),
          ['hin', 'mar', 'eng'],
          onProgress,
          prefix,
        )
        if (result.text.trim()) {
          pageTexts.push(result.text)
          pageFilteredTexts.push(result.filteredText || result.text)
          pageConfidences.push(Number(result.confidence) || 0)
        }
      }
      if (pageTexts.length > 0) {
        const languageText = normalizeText(pageTexts.join('\n'))
        const languageFilteredText = normalizeText(pageFilteredTexts.join('\n'))
        const languageFields = extractVendorFields(
          languageText,
          fieldTextOptions(languageText, languageFilteredText),
        )
        const languageConfidence =
          pageConfidences.reduce((sum, value) => sum + value, 0) / pageConfidences.length
        const quality = fallbackFieldQuality(languageFields, languageConfidence)
        if (quality > fallbackQuality) {
          fallbackQuality = quality
          fallbackText = languageText
          fallbackFilteredText = languageFilteredText || languageText
          fallbackFields = languageFields
          fallbackConfidence = languageConfidence
          fallbackGroup = { label: 'Devanagari', script: /[\u0900-\u097f]/ }
        }
      }
    }

    for (const group of FALLBACK_SCRIPT_GROUPS) {
      const pageTexts = []
      const pageFilteredTexts = []
      const pageConfidences = []
      for (let index = 0; index < Math.min(ocrSources.length, 3); index += 1) {
        const prefix =
          (ocrSources.length > 1 ? `Page ${index + 1}: ` : '') +
          `${group.label} script: `
        const result = await recognizeCanvas(
          ocrSources[index].enhanced,
          ['eng', group.code],
          onProgress,
          prefix,
        )
        if (result.text.trim()) {
          pageTexts.push(result.text)
          pageFilteredTexts.push(result.filteredText || result.text)
          pageConfidences.push(Number(result.confidence) || 0)
        }
      }
      if (pageTexts.length === 0) continue

      const languageText = normalizeText(pageTexts.join('\n'))
      const languageFilteredText = normalizeText(pageFilteredTexts.join('\n'))
      const languageFields = extractVendorFields(
        languageText,
        fieldTextOptions(languageText, languageFilteredText),
      )
      const languageConfidence = pageConfidences.reduce((sum, value) => sum + value, 0) / pageConfidences.length
      const quality = fallbackFieldQuality(languageFields, languageConfidence)
      if (quality > fallbackQuality) {
        fallbackQuality = quality
        fallbackText = languageText
        fallbackFilteredText = languageFilteredText || languageText
        fallbackFields = languageFields
        fallbackConfidence = languageConfidence
        fallbackGroup = group
      }

      const vendorMatchesScript = Boolean(
        languageFields.vendorName && group.script.test(languageFields.vendorName),
      )
      // Once a regional OCR pass finds a vendor name in that script, lock to
      // that language. Later scripts can misread one Indic script as another
      // (for example a Telugu bill read as Kannada) and must not override it.
      if (vendorMatchesScript) break
    }

    if (fallbackText) {
      const merged = mergeFieldSets(primaryFields, fallbackFields)
      const fallbackRegionalVendor = Boolean(
        fallbackFields.vendorName &&
          fallbackGroup?.script &&
          fallbackGroup.script.test(fallbackFields.vendorName),
      )
      if (fallbackRegionalVendor) {
        // The fallback OCR matched the bill's actual regional script. Prefer
        // its language-dependent fields over primary-script gibberish.
        for (const key of [
          'vendorName',
          'address',
          'serviceType',
          'billAmount',
          'mobile',
          'gstNumber',
          'panNumber',
          'ifscCode',
          'bankName',
          'bankAccountNumber',
        ]) {
          if (fallbackFields[key]) merged[key] = fallbackFields[key]
        }
        if (
          !fallbackFields.address &&
          merged.address &&
          fallbackGroup?.script &&
          !fallbackGroup.script.test(merged.address)
        ) {
          delete merged.address
        }
      } else if (fallbackFields.vendorName) {
        const primaryName = primaryFields.vendorName || ''
        const fallbackName = fallbackFields.vendorName
        const fallbackHasRegional = Boolean(fallbackGroup?.script.test(fallbackName))
        const primaryHasRegional = /[\u0900-\u097f\u0980-\u09ff\u0a00-\u0a7f\u0a80-\u0aff\u0b80-\u0bff\u0c00-\u0c7f\u0c80-\u0cff\u0d00-\u0d7f]/.test(
          primaryName,
        )
        if (
          !primaryName ||
          (fallbackHasRegional && !primaryHasRegional) ||
          (hasBusinessSuffix(fallbackName) && !hasBusinessSuffix(primaryName))
        ) {
          merged.vendorName = fallbackName
        }
      }
      if (merged.gstNumber) {
        const derivedPan = merged.gstNumber.slice(2, 12)
        if (PAN_PATTERN.test(derivedPan)) merged.panNumber = derivedPan
      }
      finalFields = merged
      finalText = normalizeText(
        [
          combinedPrimaryText,
          `[${fallbackGroup?.label || 'Regional'} OCR]\n${fallbackText}`,
        ]
          .filter(Boolean)
          .join('\n'),
      )
      finalContentText = normalizeText(
        [baseText, fallbackFilteredText || fallbackText].filter(Boolean).join('\n'),
      )
      finalLanguageHint = fallbackGroup?.label || ''
    }
  }

  onProgress({ label: 'Translating details to English', percent: 95 })
  const finalized = finalizeExtractedBill(finalFields, {
    contentText: finalContentText,
    rawText: finalText,
    usedOcr: true,
    confidence: primaryConfidence,
    languageHint: finalLanguageHint,
  })
  onProgress({ label: 'Reading finished', percent: 100 })
  return finalized
}
