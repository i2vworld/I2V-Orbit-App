import Sanscript from '@indic-transliteration/sanscript'

/**
 * Multilingual bill post-processing:
 * - detects the document script/language
 * - transliterates/translates readable vendor, address and supply text to English
 * - extracts supply items from invoice/estimate lines
 * - keeps numeric identifiers and amounts untouched
 */

const ZERO_WIDTH_PATTERN = /[\u200b-\u200f\u2060\ufeff]/g
const NATIVE_SCRIPT_RANGE = /[\u0900-\u0D7F]/
const DIGIT_RANGES = [
  [0x0660, 0x0669],
  [0x06f0, 0x06f9],
  [0x0966, 0x096f],
  [0x09e6, 0x09ef],
  [0x0a66, 0x0a6f],
  [0x0ae6, 0x0aef],
  [0x0be6, 0x0bef],
  [0x0c66, 0x0c6f],
  [0x0ce6, 0x0cef],
  [0x0d66, 0x0d6f],
]

export const SCRIPT_LANGUAGES = [
  { code: 'te', label: 'Telugu', script: 'telugu', range: [0x0c00, 0x0c7f] },
  { code: 'kn', label: 'Kannada', script: 'kannada', range: [0x0c80, 0x0cff] },
  { code: 'ml', label: 'Malayalam', script: 'malayalam', range: [0x0d00, 0x0d7f] },
  { code: 'ta', label: 'Tamil', script: 'tamil', range: [0x0b80, 0x0bff] },
  { code: 'gu', label: 'Gujarati', script: 'gujarati', range: [0x0a80, 0x0aff] },
  { code: 'bn', label: 'Bengali', script: 'bengali', range: [0x0980, 0x09ff] },
  { code: 'pa', label: 'Punjabi', script: 'gurmukhi', range: [0x0a00, 0x0a7f] },
  { code: 'or', label: 'Odia', script: 'oriya', range: [0x0b00, 0x0b7f] },
  { code: 'hi', label: 'Hindi', script: 'devanagari', range: [0x0900, 0x097f] },
]

const SCRIPT_BY_CODE = Object.fromEntries(
  SCRIPT_LANGUAGES.map((item) => [item.code, item]),
)

function isInRange(codePoint, [start, end]) {
  return codePoint >= start && codePoint <= end
}

export function normalizeSourceText(value) {
  return String(value || '')
    .normalize('NFC')
    .replace(ZERO_WIDTH_PATTERN, '')
    .replace(/\u00a0/g, ' ')
}

/** Convert regional numerals to standard ASCII digits. */
export function toAsciiDigits(value) {
  return Array.from(String(value || ''))
    .map((character) => {
      const codePoint = character.codePointAt(0)
      for (const [start, end] of DIGIT_RANGES) {
        if (codePoint >= start && codePoint <= end) {
          return String(codePoint - start)
        }
      }
      return character
    })
    .join('')
}

function countScriptCharacters(text, range) {
  let count = 0
  for (const character of text) {
    const codePoint = character.codePointAt(0)
    if (isInRange(codePoint, range)) count += 1
  }
  return count
}

function detectDevanagariLanguage(text) {
  const marathiSignals =
    /[\u0945\u0949\u0950]|आहे|आणि|करून|मध्ये|मोबाईल|कॅटरिंग|कॅटरिग|कैटरिग|टेल्ट|हाऊस|हॉउस|सग्मेलन|सग्मेळन|मांगलिक|वाहन\s*सुविधा|नाका|नागपूर|अमरावती|खांडवा|नगर|रस्ता|जिल्हा|तालुका|रुपये|एकूण|दिनांक|बिल\s*नं/i
  const hindiSignals =
    /है|और|कुल|रुपये|मोबाइल|सड़क|जिला|तहसील|दिनांक|बिल\s*संख्या|मूल्य|रकम|मांगलिक\s*कार्य/i
  const marathi = (String(text).match(new RegExp(marathiSignals.source, 'gi')) || []).length
  const hindi = (String(text).match(new RegExp(hindiSignals.source, 'gi')) || []).length
  if (marathi > 0 && marathi >= hindi) return 'Marathi'
  return 'Hindi'
}

export function detectLanguage(rawText) {
  const text = normalizeSourceText(rawText)
  const counts = SCRIPT_LANGUAGES.map((language) => ({
    language,
    count: countScriptCharacters(text, language.range),
  })).sort((left, right) => right.count - left.count)
  const latinCount = (text.match(/[A-Za-z]/g) || []).length
  const top = counts[0]
  const totalNative = counts.reduce((sum, item) => sum + item.count, 0)
  if (
    !top ||
    top.count === 0 ||
    (latinCount > 0 && (totalNative < 12 || totalNative < latinCount * 0.25))
  ) {
    return {
      code: 'en',
      label: 'English',
      script: null,
      mixed: false,
      nativeCount: totalNative,
      latinCount,
    }
  }
  let label = top.language.label
  if (top.language.code === 'hi') {
    label = detectDevanagariLanguage(text)
  }
  const nativeCount = totalNative
  return {
    code: top.language.code === 'hi' && label === 'Marathi' ? 'mr' : top.language.code,
    label,
    script: top.language.script,
    mixed: nativeCount > 0 && latinCount >= 4,
    nativeCount,
    latinCount,
  }
}

function languageForText(text) {
  const clean = normalizeSourceText(text)
  let best = null
  for (const language of SCRIPT_LANGUAGES) {
    const count = countScriptCharacters(clean, language.range)
    if (count > 0 && (!best || count > best.count)) best = { ...language, count }
  }
  return best
}

function titleCaseWord(word) {
  if (!word) return word
  if (/^[A-Z0-9&./-]+$/.test(word)) return word
  const lower = word.toLowerCase()
  return lower.charAt(0).toUpperCase() + lower.slice(1)
}

function sentenceCaseEnglish(value) {
  return String(value || '')
    .replace(/\s+/g, ' ')
    .trim()
}

// Native terms mapped directly to exact English terms. Keeping this lookup
// script-aware avoids inventing translations while still producing English.
const TERM_GROUPS = [
  {
    en: 'Catering',
    native: [
      'कॅटरिंग', 'कैटरिंग', 'कैटरिग', 'कॅटरिग', 'केटरिंग', 'केटरिग',
      'કેટરિંગ', 'કેટરીંગ', 'భోజనం', 'విందు', 'కేటరింగ్', 'క్యాటరింగ్', 'కెటరింగ్',
      'உணவு', 'விருந்து', 'கேட்டரிங்', 'ಊಟ', 'ಭೋಜನ', 'ಕೇಟರಿಂಗ್', 'ಕೆಟರಿಂಗ್', 'ಅಡುಗೆ',
      'കേറ്ററിംഗ്', 'കാറ്ററിംഗ്', 'ഭക്ഷണം', 'ഊട്ട്', 'খাবার', 'ভোজ', 'কেটারিং', 'ক্যাটারিং',
      'ਭੋਜਨ', 'ਖਾਣਾ', 'ਕੇਟਰਿੰਗ', 'ਕੈਟਰਿੰਗ', 'કેટરિંગ', 'केटरिंग',
    ],
  },
  {
    en: 'Caterers',
    native: [
      'कॅटरर्स', 'केटरर्स', 'कैटरर्स', 'कैटरर', 'કેટરર્સ', 'కేటరర్స్', 'క్యాటరర్స్',
      'கேட்டரர்ஸ்', 'ಕೇಟರರ್ಸ್', 'കാറ്ററേഴ്സ്', 'কেটারার্স', 'ਕੇਟਰਰਸ',
    ],
  },
  {
    en: 'Tent',
    native: [
      'टेंट', 'टेन्ट', 'टेल्ट', 'तंबू', 'तम्बू', 'मंडप', 'ટેન્ટ', 'મંડપ', 'તંબૂ',
      'టెంట్', 'మండపం', 'గుడారం', 'டெண்ட்', 'பந்தல்', 'கூடாரம்', 'ಟೆಂಟ್', 'ಮಂಟಪ', 'ಗುಡಾರ',
      'ടെന്റ്', 'മണ്ഡപം', 'കൂടാരം', 'টেন্ট', 'প্যান্ডেল', 'তাঁবু', 'ਟੈਂਟ', 'ਮੰਡਪ', 'ਤੰਬੂ',
    ],
  },
  {
    en: 'House',
    native: [
      'हाउस', 'हाऊस', 'हौस', 'હાઉસ', 'હોઉસ', 'హౌస్', 'హాఉస్', 'ஹவுஸ்', 'ಹೌಸ್',
      'ഹൗസ്', 'ഹൌസ്', 'হাউস', 'ਹਾਊਸ', 'ਹਾਉਸ',
    ],
  },
  {
    en: 'Hotel',
    native: ['हॉटेल', 'होटल', 'હોટેલ', 'હોટલ', 'హోటల్', 'హోటెల్', 'ஹோட்டல்', 'ಹೋಟೆಲ್', 'ഹോട്ടൽ', 'হোটেল', 'ਹੋਟਲ'],
  },
  {
    en: 'Restaurant',
    native: ['रेस्टॉरंट', 'रेस्टोरंट', 'रेस्टुरंट', 'રેસ્ટોરન્ટ', 'రెస్టారెంట్', 'ரெஸ்டாரண்ட்', 'ரெஸ்டாரன்ட்', 'ರೆಸ್ಟೋರೆಂಟ್', 'റസ്റ്റോറന്റ്', 'রেস্টুরেন্ট', 'ਰੈਸਟੋਰੈਂਟ'],
  },
  {
    en: 'Printing',
    native: [
      'प्रिंटिंग', 'छपाई', 'પ્રિન્ટિંગ', 'પ્રિન્ટીંગ', 'ప్రింటింగ్', 'ప్రింటింగ్‌',
      'பிரிண்டிங்', 'ಪ್ರಿಂಟಿಂಗ್', 'പ്രിന്റിംഗ്', 'প্রিন্টিং', 'ਪ੍ਰਿੰਟਿੰਗ',
    ],
  },
  {
    en: 'Press',
    native: ['प्रेस', 'પ્રેસ', 'ప్రెస్', 'பிரஸ்', 'ಪ್ರೆಸ್', 'പ്രസ്സ്', 'প্রেস', 'ਪ੍ਰੈਸ'],
  },
  {
    en: 'Printers',
    native: ['प्रिंटर्स', 'प्रिंटर', 'પ્રિન્ટર્સ', 'ప్రింటర్స్', 'பிரிண்டர்ஸ்', 'ಪ್ರಿಂಟರ್ಸ್', 'പ്രിന്റർസ്', 'প্রিন্টার্স', 'ਪ੍ਰਿੰਟਰਜ਼'],
  },
  {
    en: 'Services',
    native: [
      'सर्व्हिसेस', 'सेवा', 'સર્વિસીસ', 'સર્વિસ', 'సర్వీసెస్', 'సర్వీస్', 'ಸೇವೆ',
      'சேவை', 'ಸೇವೆ', 'സേവനം', 'সার্ভিসেস', 'সার্ভিস', 'ਸਰਵਿਸਿਜ਼', 'ਸੇਵਾ',
    ],
  },
  {
    en: 'Traders',
    native: ['ट्रेडर्स', 'વ્યાપારી', 'ટ્રેડર્સ', 'ట్రేడర్స్', 'டிரேடர்ஸ்', 'ಟ್ರೇಡರ್ಸ್', 'ട്രേഡേഴ്സ്', 'ট্রেডার্স', 'ਟ੍ਰੇਡਰਜ਼'],
  },
  {
    en: 'Enterprises',
    native: ['एंटरप्राइज', 'एंटरप्राइजेस', 'એન્ટરપ્રાઇઝ', 'ఎంటర్‌ప్రైజెస్', 'ఎంటర్‌ప్రైజ్', 'என்டர்பிரைசஸ்', 'ಎಂಟರ್‌ಪ್ರೈಸಸ್', 'എന്റർപ്രൈസസ്', 'এন্টারপ্রাইজ', 'ਐਂਟਰਪ੍ਰਾਈਜ਼'],
  },
  {
    en: 'Company',
    native: ['कंपनी', 'કંપની', 'కంపెనీ', 'கம்பெனி', 'நிறுவனம்', 'ಕಂಪನಿ', 'ಸಂಸ್ಥೆ', 'കമ്പനി', 'কোম্পানি', 'ਕੰਪਨੀ'],
  },
  {
    en: 'Store',
    native: ['स्टोअर', 'स्टोर्स', 'સ્ટોર', 'સ્ટોર્સ', 'స్టోర్', 'స్టోర్స్', 'ஸ்டோர்', 'ஸ்டோர்ஸ்', 'ಸ್ಟೋರ್', 'ಸ್ಟೋರ್ಸ್', 'സ്റ്റോർ', 'স্টোর', 'ਸਟੋਰ'],
  },
  {
    en: 'Suppliers',
    native: ['सप्लायर्स', 'સપ્લાયર્સ', 'సప్లయర్స్', 'சப்ளையர்ஸ்', 'ಸಪ್ಲೈಯರ್ಸ್', 'സപ്ലയേഴ്സ്', 'সাপ্লায়ার্স', 'ਸਪਲਾਇਰਜ਼'],
  },
  {
    en: 'Distributors',
    native: ['डिस्ट्रिब्युटर्स', 'ડિસ્ટ્રિબ્યુટર્સ', 'డిస్ట్రిబ్యూటర్స్', 'டிஸ்ட்ரிபியூட்டர்ஸ்', 'ಡಿಸ್ಟ್ರಿಬ್ಯೂಟರ್ಸ್', 'ডিস্ট্রিবিউটার্স', 'ਡਿਸਟ੍ਰੀਬਿਊਟਰਜ਼'],
  },
  {
    en: 'Transport',
    native: ['ट्रान्सपोर्ट', 'ट्रॅव्हल्स', 'ટ્રાન્સપોર્ટ', 'ટ્રાવેલ્સ', 'ట్రాన్స్‌పోర్ట్', 'ట్రావెల్స్', 'டிரான்ஸ்போர்ட்', 'டிராவெல்ஸ்', 'ಟ್ರಾನ್ಸ್‌ಪೋರ್ಟ್', 'ಟ್ರಾವೆಲ್ಸ್', 'ട്രാൻസ്പോർട്ട്', 'ട്രാവൽസ്', 'ট্রান্সপোর্ট', 'ਟਰਾਂਸਪੋਰਟ', 'ਟ੍ਰੈਵਲਜ਼'],
  },
  {
    en: 'Sound',
    native: ['साउंड', 'साऊंड', 'સાઉન્ડ', 'సౌండ్', 'ஒலி', 'ಸೌಂಡ್', 'സൗണ്ട്', 'সাউন্ড', 'ਸਾਊਂਡ'],
  },
  {
    en: 'Lighting',
    native: ['लाईट', 'લાઇટ', 'లైట్', 'விளக்கு', 'ಬೆಳಕು', 'ലൈറ്റ്', 'আলো', 'ਲਾਈਟ'],
  },
  {
    en: 'Decorations',
    native: ['डेकोरेशन', 'સજાવટ', 'అలంకరణ', 'அலங்காரம்', 'ಅಲಂಕಾರ', 'അലങ്കാരം', 'সাজসজ্জা', 'ਸਜਾਵਟ'],
  },
  {
    en: 'Events',
    native: ['इव्हेंट', 'ઇવેન્ટ', 'ఈవెంట్', 'நிகழ்வு', 'ಈವೆಂಟ್', 'ഇവന്റ്', 'ইভেন্ট', 'ਇਵੈਂਟ'],
  },
  {
    en: 'Tent House',
    native: ['టెంట్ హౌస్', 'ಟೆಂಟ್ ಹೌಸ್', 'டெண்ட் ஹவுஸ்', 'टेंट हाउस', 'टेन्ट हाउस', 'ടെന്റ് ഹൗസ്', 'ટેન્ટ હાઉસ', 'টেন্ট হাউস', 'ਟੈਂਟ ਹਾਊਸ'],
  },
  {
    en: 'Bank',
    native: ['बँक', 'बैंक', 'બેંક', 'బ్యాంక్', 'బ్యాంకు', 'வங்கி', 'ಬ್ಯಾಂಕ್', 'ബാങ്ക്', 'ব্যাংক', 'ਬੈਂਕ'],
  },
  {
    en: 'State',
    native: ['राज्य', 'રાજ્ય', 'రాష్ట్రం', 'రాష్ట్ర', 'மாநிலம்', 'ರಾಜ್ಯ', 'സംസ്ഥാനം', 'রাজ্য', 'ਰਾਜ'],
  },
  {
    en: 'India',
    native: ['भारत', 'ભારત', 'భారతదేశం', 'భారత్', 'இந்தியா', 'ಭಾರತ', 'ഇന്ത്യ', 'ভারত', 'ਭਾਰਤ'],
  },
  {
    en: 'Road',
    native: ['रोड', 'मार्ग', 'રોડ', 'માર્ગ', 'రోడ్', 'రోడ్డు', 'మార్గం', 'ரோடு', 'சாலை', 'ರಸ್ತೆ', 'ಮಾರ್ಗ', 'റോഡ്', 'റോഡ', 'রোড', 'রাস্তা', 'ਰੋਡ', 'ਸੜਕ'],
  },
  {
    en: 'Street',
    native: ['गल्ली', 'વీથી', 'ગલી', 'వీధి', 'தெரு', 'ಬೀದಿ', 'വീഥി', 'গলি', 'ਗਲੀ'],
  },
  {
    en: 'Nagar',
    native: ['नगर', 'નગર', 'నగర్', 'நகர்', 'ನಗರ', 'നഗർ', 'নগর', 'ਨਗਰ'],
  },
  {
    en: 'Colony',
    native: ['कॉलनी', 'કોલોની', 'కాలనీ', 'காலனி', 'ಕಾಲೋನಿ', 'കോളനി', 'কলোনি', 'ਕਲੋਨੀ'],
  },
  {
    en: 'District',
    native: ['जिल्हा', 'जिला', 'જિલ્લો', 'જિલ્લા', 'జిల్లా', 'மாவட்டம்', 'ಜಿಲ್ಲೆ', 'ജില്ല', 'জেলা', 'ਜ਼ਿਲ੍ਹਾ'],
  },
  {
    en: 'Taluka',
    native: ['तालुका', 'તાલુકો', 'తాలూకా', 'தாலுகா', 'ತಾಲೂಕು', 'താലൂക്ക്', 'তালুক', 'ਤਹਿਸੀਲ'],
  },
  {
    en: 'And',
    native: ['एवं', 'आणि', 'మరియు', 'ಮತ್ತು', 'மற்றும்', 'மற்றும்', 'এবং', 'ਅਤੇ', 'ഒപ്പം', 'ಮತ್ತು', 'మరి'],
  },
  {
    en: 'Water',
    native: ['पानी', 'पाणी', 'પાણી', 'నీరు', 'వాటర్', 'தண்ணீர்', 'ನೀರು', 'വെള്ളം', 'জল', 'পানি', 'ਪਾਣੀ'],
  },
  {
    en: 'Chairs',
    native: ['कुर्सी', 'कुर्सियां', 'ખુરશી', 'ખુરશીઓ', 'కుర్చీ', 'కుర్చీలు', 'நாற்காலி', 'நாற்காலிகள்', 'ಕುರ್ಚಿ', 'ಕುರ್ಚಿಗಳು', 'കസേര', 'কুರ್ಸি', 'চেয়ার', 'ਕੁਰਸੀ', 'ਕੁਰਸੀਆਂ'],
  },
  {
    en: 'Chair',
    native: ['खुर्ची', 'ખુરશી', 'కుర్చీ', 'நாற்காலி', 'ಕುರ್ಚಿ', 'കസേര', 'চেয়ার', 'ਕੁਰਸੀ'],
  },
  {
    en: 'Tables',
    native: ['टेबल', 'मेज', 'ટેબલ', 'బల్లలు', 'బల్ల', 'టేబుల్', 'மேசை', 'மேசைகள்', 'ಮೇಜು', 'ಮೇಜುಗಳು', 'മേശ', 'টেবিল', 'ਮੇਜ਼'],
  },
  {
    en: 'Beds',
    native: ['बिस्तर', 'बेड', 'પથારી', 'બેડ', 'మంచం', 'బెడ్', 'கட்டில்', 'ಬೆಡ್', 'ಹಾಸಿಗೆ', 'കിടക്ക', 'বিছানা', 'ਮੰਜਾ', 'ਬੈੱਡ'],
  },
  {
    en: 'Sofa',
    native: ['सोफा', 'સોફા', 'సోఫా', 'சோஃபா', 'ಸೋಫಾ', 'സോഫ', 'সোফা', 'ਸੋਫਾ'],
  },
  {
    en: 'Table',
    native: ['टेबल', 'મેજ', 'టేబుల్', 'மேசை', 'ಮೇಜು', 'മേശ', 'টেবিল', 'ਮੇਜ਼'],
  },
  {
    en: 'Curtains',
    native: ['पडदे', 'પડદા', 'కర్టెన్లు', 'திரைச்சீலை', 'ಪರದೆ', 'കർട്ടൻ', 'পর্দা', 'ਪਰਦੇ'],
  },
  {
    en: 'Flowers',
    native: ['फुले', 'ફૂલો', 'పూలు', 'மலர்கள்', 'ಹೂವು', 'ಪುഷ്പങ്ങൾ', 'പുഷ്പങ്ങൾ', 'ফুল', 'ਫੁੱਲ'],
  },
  {
    en: 'Banner',
    native: ['बॅनर', 'બેનર', 'బ్యానర్', 'பேனர்', 'ಬ್ಯಾನರ್', 'ബാനർ', 'ব্যানার', 'ਬੈਨਰ'],
  },
  {
    en: 'Invitation Card',
    native: ['निमंत्रण पत्र', 'આમંત્રણ પત્ર', 'ఆహ్వాన పత్రిక', 'அழைப்பிதழ்', 'ಆಮಂತ್ರಣ ಪತ್ರ', 'ക്ഷണക്കത്ത്', 'নিমন্ত্রণ পত্র', 'ਸੱਦਾ ਪੱਤਰ'],
  },
  {
    en: 'Bookings',
    native: ['बुकिंग', 'બુકિંગ', 'బుకింగ్', 'பதிவு', 'ಬುಕಿಂಗ್', 'ബുക്കിംഗ്', 'বুকিং', 'ਬੁਕਿੰਗ'],
  },
  {
    en: 'Food',
    native: ['भोजन', 'ભોજન', 'ఆహారం', 'உணவு', 'ಆಹಾರ', 'ഭക്ഷണം', 'খাবার', 'ਭੋਜਨ'],
  },
  {
    en: 'Plates',
    native: ['प्लेट', 'પ્લેટ', 'ప్లేట్లు', 'தட்டு', 'ಪ್ಲೇಟ್', 'പ്ലേറ്റ്', 'প্লেট', 'ਪਲੇਟ'],
  },
  {
    en: 'Glasses',
    native: ['ग्लास', 'ગ્લાસ', 'గ్లాసులు', 'கிளாஸ்', 'ಗ್ಲಾಸ್', 'ഗ്ലാസ്', 'গ্লাস', 'ਗਲਾਸ'],
  },
  {
    en: 'Speakers',
    native: ['स्पीकर', 'સ્પીકર', 'స్పీకర్', 'ஸ்பீக்கர்', 'ಸ್ಪೀಕರ್', 'സ്പീക്കർ', 'স্পিকার', 'ਸਪੀਕਰ'],
  },
  {
    en: 'Vehicle',
    native: ['वाहन', 'દરેક વાહન', 'વાહન', 'వాహనం', 'வாகனம்', 'ವಾಹನ', 'വാഹനം', 'যানবাহন', 'ਵਾਹਨ'],
  },
]

// Common menu/line-item words across scripts. These are used to identify
// supplied items in OCR text and translate them into concise English names.
const ITEM_TERMS = [
  { en: 'Chairs', native: ['కుర్చీలు', 'కుర్చీ', 'ಕುರ್ಚಿಗಳು', 'ಕುರ್ಚಿ', 'कुर्सियां', 'कुर्सी', 'ખુરશીઓ', 'ખુરશી', 'நாற்காலிகள்', 'நாற்காலி', 'കസേരകൾ', 'চেয়ার', 'ਕੁਰਸੀਆਂ', 'ਕੁਰਸੀ'] },
  { en: 'Tables', native: ['టేబుళ్లు', 'టేబుల్స్', 'బల్లలు', 'ಮೇಜುಗಳು', 'मेज', 'टेबल', 'ટેબલ', 'மேசைகள்', 'மேசை', 'മേശകൾ', 'টেবিল', 'ਮੇਜ਼'] },
  { en: 'Beds', native: ['బెడ్', 'మంచం', 'ಬೆಡ್', 'ಹಾಸಿಗೆ', 'बिस्तर', 'बेड', 'બેડ', 'படுக்கை', 'கட்டில்', 'കിടക്ക', 'বিছানা', 'ਮੰਜਾ'] },
  { en: 'Water', native: ['నీరు', 'వాటర్', 'ನೀರು', 'വാട്ടർ', 'पानी', 'પાણી', 'தண்ணீர்', 'জল', 'পানি', 'ਪਾਣੀ'] },
  { en: 'Wall Wrap Banner', native: ['వాల్ ర్యాప్ బ్యానర్', 'ವಾಲ್ ರ್ಯಾಪ್ ಬ್ಯಾನರ್', 'वॉल रॅप बॅनर', 'વોલ રેપ બેનર'] },
  { en: 'Invitation Card', native: ['ఇన్విటేషన్ కార్డ్', 'ಇನ್ವಿಟೇಶನ್ ಕಾರ್ಡ್', 'निमंत्रण पत्र', 'નિમંત્રણ કાર્ડ', 'அழைப்பிதழ்'] },
  { en: 'Printing Material', native: ['ప్రింటింగ్ మెటీరియల్', 'ಪ್ರಿಂಟಿಂಗ್ ಮೆಟೀರಿಯಲ್', 'प्रिंटिंग मटेरियल', 'પ્રિન્ટિંગ મટીરિયલ'] },
  { en: 'Tent Material', native: ['టెంట్ మెటీరియల్', 'ಟೆಂಟ್ ಮೆಟೀರಿಯಲ್', 'टेंट मटेरियल', 'ટેન્ટ મટીરિયલ'] },
  { en: 'Sound Equipment', native: ['సౌండ్ పరికరాలు', 'ಸೌಂಡ್ ಸಾಮಗ್ರಿ', 'साउंड उपकरण', 'સાઉન્ડ સાધનો'] },
]

const EXTRA_NATIVE_TERMS = {
  'అమ్చికా': 'Ambika',
  'అంబిక': 'Ambika',
  'ಅಮ್ಚಿಕಾ': 'Ambika',
  'अंबिका': 'Ambika',
  'गुरु': 'Guru',
  'గురు': 'Guru',
  'ಮುಂದೆ': 'In front of',
  'ముందు': 'In front of',
  'ದ್ವಾರ': 'Dwara',
  'ದ್ವಾರದ': 'Dwara',
  'ദ്വാര': 'Dwara',
  'ദ్వార': 'Dwara',
  'ദ്വാരം': 'Dwara',
  'ನಾಕಾ': 'Naka',
  'నాకా': 'Naka',
  'ಖಾಂಡ್ವಾ': 'Khandwa',
  'భాండ్వా': 'Bhandwa',
  'ಎಂ': 'M',
  'ಪಿ': 'P',
  'ఎం': 'M',
  'పి': 'P',
  'എം': 'M',
  'പി': 'P',
}

const NATIVE_TERM_LOOKUP = new Map()
const ROMAN_TERM_LOOKUP = new Map()

function normaliseLookupKey(value) {
  return normalizeSourceText(value)
    .toLowerCase()
    .replace(/[^\p{L}\p{M}\p{N}]/gu, '')
}

function registerTerm(english, nativeList = [], romanList = []) {
  nativeList.forEach((term) => {
    if (!term) return
    NATIVE_TERM_LOOKUP.set(normaliseLookupKey(term), english)
  })
  romanList.forEach((term) => {
    if (!term) return
    ROMAN_TERM_LOOKUP.set(normaliseLookupKey(term), english)
  })
}

TERM_GROUPS.forEach((group) => registerTerm(group.en, group.native))
ITEM_TERMS.forEach((group) => registerTerm(group.en, group.native))
Object.entries(EXTRA_NATIVE_TERMS).forEach(([native, english]) => {
  NATIVE_TERM_LOOKUP.set(normaliseLookupKey(native), english)
})

// Common romanisation variants produced from regional words after stripping
// diacritics (for example Telugu "క్యాటరింగ్" -> "kyataring").
const ROMAN_TERM_GROUPS = [
  ['Catering', ['catering', 'caterers', 'kyataring', 'kyatarig', 'katarig', 'ketaring', 'ketarig', 'kettarig', 'katarimg', 'kyatarimg']],
  ['Tent', ['tent', 'temt', 'tenta', 'tempt', 'tenthouse', 'mandap', 'mandapam']],
  ['House', ['house', 'haus', 'hausa', 'hous']],
  ['Printing', ['printing', 'printhing', 'print', 'printer', 'printers']],
  ['Services', ['services', 'service', 'seva', 'seva']],
  ['Traders', ['traders', 'trader', 'vyapari', 'vyapari']],
  ['Enterprises', ['enterprises', 'enterprise', 'enterprices']],
  ['Company', ['company', 'kampani', 'compani']],
  ['Tent House', ['tenthosue', 'tenthous']],
  ['Hotel', ['hotel', 'hotel']],
  ['Restaurant', ['restaurant', 'restarant']],
  ['Store', ['store', 'stores', 'stor']],
  ['Transport', ['transport', 'travels', 'travel', 'tranport']],
  ['Sound', ['sound', 'saund']],
  ['Lighting', ['light', 'lights', 'lighting', 'lait']],
  ['Road', ['road', 'roda', 'rasta', 'rasthe', 'marg', 'marga', 'sadak']],
  ['Street', ['street', 'strit', 'galli', 'gali', 'veedhi', 'vedi', 'theru', 'bidi']],
  ['Nagar', ['nagar', 'nagara']],
  ['Colony', ['colony', 'coloni', 'kaloni', 'koloni']],
  ['District', ['district', 'dist', 'jilla', 'jilha', 'zilla']],
  ['Taluka', ['taluka', 'taluk', 'taluka']],
  ['Water', ['water', 'vatar', 'vatar', 'niru']],
  ['Chairs', ['chairs', 'chair', 'kurchi', 'kurchilu', 'kurchigalu', 'kursi', 'kursiyan', 'khursi', 'narkali']],
  ['Tables', ['tables', 'table', 'tebul', 'mej', 'meju', 'mesai']],
  ['Beds', ['beds', 'bed', 'mancham', 'manja', 'bistar', 'kattil']],
  ['Plates', ['plates', 'plate', 'tattu']],
  ['Glasses', ['glasses', 'glass']],
  ['Speakers', ['speaker', 'speakers', 'spikar']],
  ['Ambika', ['ambika', 'ambica', 'amchika', 'amcika', 'amchika']],
]
ROMAN_TERM_GROUPS.forEach(([english, terms]) => registerTerm(english, [], terms))

for (let amount = 1; amount <= 10; amount += 1) {
  const amountTerm = amount === 1 ? 'One' : amount.toString()
  const group = [
    'One', 'Two', 'Three', 'Four', 'Five', 'Six', 'Seven', 'Eight', 'Nine', 'Ten',
  ][amount - 1]
  if (!group) continue
  ROMAN_TERM_LOOKUP.set(normaliseLookupKey(amountTerm), group)
}

function scriptForToken(token) {
  return languageForText(token)
}

function preprocessForSanscript(text) {
  return String(text || '')
    .replace(/\u0945/g, '\u0947')
    .replace(/\u0949/g, '\u094b')
    .replace(/\u200c|\u200d/g, '')
}

function romanizeToken(token) {
  const language = scriptForToken(token)
  if (!language) return String(token || '')
  let result = String(token || '')
  try {
    result = Sanscript.t(preprocessForSanscript(token), language.script, 'iast')
  } catch {
    result = String(token || '')
  }
  result = result
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(NATIVE_SCRIPT_RANGE, '')
    .replace(/mg/g, 'ng')
    .replace(/mt/g, 'nt')
    .replace(/ch/g, 'ch')
    .replace(/[^A-Za-z0-9&./'\-]/g, '')
  return result
}

function romanVariants(roman) {
  const base = String(roman || '').toLowerCase().replace(/[^a-z]/g, '')
  if (!base) return []
  const variants = new Set([base])
  const add = (value) => {
    if (value) variants.add(value)
  }
  const queue = [base]
  for (let index = 0; index < queue.length && variants.size < 20; index += 1) {
    const value = queue[index]
    if (value.endsWith('a') && value.length > 3) {
      const trimmed = value.slice(0, -1)
      if (!variants.has(trimmed)) {
        variants.add(trimmed)
        queue.push(trimmed)
      }
    }
    if (value.includes('mg')) add(value.replace(/mg/g, 'ng'))
    if (value.includes('mt')) add(value.replace(/mt/g, 'nt'))
    if (value.includes('ch')) add(value.replace(/ch/g, 'c'))
    if (value.includes('sh')) add(value.replace(/sh/g, 's'))
    if (value.includes('aa')) add(value.replace(/aa/g, 'a'))
    if (value.includes('ee')) add(value.replace(/ee/g, 'i'))
    if (value.includes('oo')) add(value.replace(/oo/g, 'u'))
    if (value.includes('v')) add(value.replace(/v/g, 'b'))
    if (value.includes('b')) add(value.replace(/b/g, 'v'))
  }
  return [...variants]
}

function lookupNativeToken(token) {
  const key = normaliseLookupKey(token)
  if (!key) return null
  return NATIVE_TERM_LOOKUP.get(key) || null
}

function lookupRomanToken(roman) {
  for (const variant of romanVariants(roman)) {
    const hit = ROMAN_TERM_LOOKUP.get(variant)
    if (hit) return hit
  }
  const romanKey = normaliseLookupKey(roman)
  return ROMAN_TERM_LOOKUP.get(romanKey) || null
}

function translateNativeToken(token, options = {}) {
  const direct = lookupNativeToken(token)
  if (direct) return direct
  const roman = romanizeToken(token)
  const mapped = lookupRomanToken(roman)
  if (mapped) return mapped
  if (!roman) return ''
  return options.titleCase === false ? roman.toLowerCase() : titleCaseWord(roman)
}

const TOKEN_PATTERN = /[\p{L}\p{M}\p{N}]+|[^\p{L}\p{M}\p{N}]+/gu

export function translateGeneralText(rawText, options = {}) {
  const text = normalizeSourceText(toAsciiDigits(rawText))
  if (!text) return ''
  const pieces = []
  for (const piece of text.match(TOKEN_PATTERN) || []) {
    if (!/[\p{L}\p{M}\p{N}]/u.test(piece)) {
      pieces.push(piece)
      continue
    }
    if (/^\d+[A-Za-z]?$/.test(piece) || /^[0-9A-Za-z]*\d[0-9A-Za-z]*$/.test(piece)) {
      // Preserve invoice numbers, GST/PAN/IFSC/account/mobile values and
      // quantities exactly.
      pieces.push(piece)
      continue
    }
    if (NATIVE_SCRIPT_RANGE.test(piece)) {
      pieces.push(translateNativeToken(piece, options))
      continue
    }
    // Already English / Latin text
    if (options.titleCase && /^[a-z]+$/.test(piece) && !options.preserveCase) {
      pieces.push(titleCaseWord(piece))
    } else {
      pieces.push(piece)
    }
  }
  return sentenceCaseEnglish(pieces.join(''))
    .replace(/\s+([,.;:!?])/g, '$1')
    .replace(/\(\s+/g, '(')
    .replace(/\s+\)/g, ')')
}

export function translateVendorName(rawName) {
  if (!rawName) return ''
  const translated = translateGeneralText(rawName, { titleCase: true })
  return sentenceCaseEnglish(translated)
    .replace(/\s+&\s+/g, ' & ')
    .replace(/\bAnd\b/g, '&')
    .trim()
}

export function translateAddress(rawAddress) {
  if (!rawAddress) return ''
  const translated = translateGeneralText(rawAddress, { titleCase: true })
  return sentenceCaseEnglish(translated)
    .replace(/,\s*,/g, ',')
    .replace(/\s+([,.)])/g, '$1')
    .trim()
}

export function translateBankName(rawBankName) {
  if (!rawBankName) return ''
  const trimmed = String(rawBankName).trim()
  if (!NATIVE_SCRIPT_RANGE.test(trimmed)) return trimmed
  return translateGeneralText(trimmed, { titleCase: true }).trim()
}

function normaliseLine(line) {
  return normalizeSourceText(toAsciiDigits(line)).replace(/\s+/g, ' ').trim()
}

function isExcludedItemLine(line) {
  return /(?:total|grand\s*total|sub\s*total|subtotal|tax|gst|cgst|sgst|igst|vat|discount|advance|balance|payable|amount\s*in\s*words|invoice|bill\s*no|bill\s*number|dated|date\b|mobile|phone|email|e-mail|address|gstin|pan\b|ifsc|account|bank|state\s*name|place\s*of\s*supply|terms|delivery\s*note|dispatch|buyer|consignee|ship\s*to|bill\s*to|signature|thank|computer\s*generated|continued|page\s*number|declaration|proprietor|authorised|authorized|udyam|irn\b|ack\s*no|eway|e-way|challan|sr\.?\s*no|sl\.?\s*no|description\s*qty|rate\s*amount|qty\.?\s*rate)/i.test(
    line,
  ) || /(?:एकूण|कुल|बिल\s*नं|दिनांक|जीएसटी|मोबाइल|फोन|पत्ता|पता|ಒಟ್ಟು|ಮೊತ್ತ|మొత్తం|రూపాయ|ರೂಪಾಯಿ|ದಿನಾಂಕ|ಮೊಬೈಲ್|മൊത്തം|ആകെ|ಬಿಲ್|ఇన్వాయిస్|চালান|মোট|বিল|ਕੁੱਲ|ਬਿੱਲ|दाम|रक्कम|रकम)/i.test(
    line,
  )
}

function hasItemEvidence(line) {
  if (/[=:]\s*(?:₹|rs\.?|inr)?\s*\d/i.test(line)) return true
  if (/₹|\brs\.?\b|\binr\b/i.test(line)) return true
  if (/\b(?:qty|quantity|rate|amount|total)\b/i.test(line)) return true
  if (/(?:\d+\s*[xX×*]\s*\d+|\d[\d,]*\.\d{2})/.test(line)) return true
  if (/^\s*(?:\d+[).\-]?|[①-⑳]|[-*•])\s+[\p{L}][\p{L}\p{M}\s&.'-]*\d/u.test(line)) {
    return true
  }
  if (/[₹]|\b(?:rs\.?|inr)\b/i.test(line)) return true
  return false
}

function capacityFromLine(line) {
  const qty = line.match(/\bqty\b[^\d]{0,8}(\d+(?:\.\d+)?)/i)
  return qty ? Number(qty[1]) : null
}

function amountFromLine(line) {
  const values = [...line.matchAll(/(?:₹|rs\.?|inr)?\s*(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)/gi)]
    .map((match) => Number(match[1].replace(/,/g, '')))
    .filter((value) => Number.isFinite(value) && value > 0)
  if (values.length === 0) return null
  return values[values.length - 1]
}

function rawDescriptionFromLine(line) {
  let clean = line
    .replace(/^\s*(?:\d+[).:\-]|[①-⑳]|[-*•])\s*/, '')
    .replace(/\b(?:qty|quantity|rate|amount|hsn\/sac|hsn|sac)\b/gi, ' ')
    .replace(/[₹₹]/g, ' ')
  clean = clean.split(/[=:]/)[0]
  clean = clean.replace(/\s+\b(?:rs\.?|inr)\b.*$/i, ' ').trim()
  const descriptionMatch = clean.match(/^[\p{L}\p{M}][\p{L}\p{M}\p{N}&+./'’\- ]{1,90}/u)
  let description = descriptionMatch ? descriptionMatch[0] : clean
  description = description
    .replace(/\b\d+(?:\s*[xX×*]\s*\d+)?\b.*$/, ' ')
    .replace(/\b\d{3,}\b.*$/, ' ')
    .replace(/\b(?:sr\.?\s*no|sl\.?\s*no|description|particulars?)\b/gi, ' ')
    .replace(/^[\s.,;:|\-–—]+/, '')
    .replace(/[\s.,;:|\-–—]+$/, '')
    .replace(/\s+/g, ' ')
    .trim()
  if (description.length < 2 || description.length > 90) return ''
  if (!/[\p{L}\p{M}]{2,}/u.test(description)) return ''
  if (isExcludedItemLine(description)) return ''
  return description
}

function isReasonableItemDescription(description) {
  const clean = normalizeSourceText(description).trim()
  if (!clean || clean.length < 2 || clean.length > 90) return false
  if (/[®©™|\\[\]{}<>^~=*_]/u.test(clean)) return false
  const hasNative = NATIVE_SCRIPT_RANGE.test(clean)
  const hasLatin = /[A-Za-z]/.test(clean)
  // Mixed native + Latin OCR garbage (for example "న HET") is only kept
  // when it matched a known item above; unknown mixed lines are noise.
  if (hasNative && hasLatin) return false
  const words = clean
    .split(/\s+/)
    .map((word) => word.replace(/^[.,;:()\-]+|[.,;:()\-]+$/g, ''))
    .filter(Boolean)
  if (words.length === 0) return false
  if (hasNative) {
    return (
      words.some((word) => [...word].length >= 3) &&
      words.every((word) => [...word].length >= 2)
    )
  }
  if (!hasLatin) return false
  const alphaWords = words.filter((word) => /[A-Za-z]/.test(word))
  if (alphaWords.length === 0) return false
  if (!alphaWords.every((word) => /^[A-Za-z][A-Za-z&./'\-]*$/.test(word))) {
    return false
  }
  if (alphaWords.some((word) => word.length === 1)) return false
  return alphaWords.some((word) => word.replace(/[^A-Za-z]/g, '').length >= 3)
}

function translatedItemName(rawDescription) {
  const cleaned = normalizeSourceText(rawDescription).trim()
  if (!cleaned) return ''
  if (!NATIVE_SCRIPT_RANGE.test(cleaned)) {
    return sentenceCaseEnglish(cleaned)
      .replace(/\b\w/g, (character) => character.toUpperCase())
  }
  // Prefer direct item term matches anywhere in the item description.
  for (const item of ITEM_TERMS) {
    for (const native of item.native) {
      if (native && cleaned.includes(native)) return item.en
    }
  }
  return translateGeneralText(cleaned, { titleCase: true })
}

function extractKnownItemName(line) {
  const cleaned = normalizeSourceText(toAsciiDigits(line))
  for (const item of ITEM_TERMS) {
    for (const native of item.native) {
      if (native && cleaned.includes(native)) return item.en
    }
  }
  const englishKnown = [
    ['Wall Wrap Banner', /wall\s*wrap\s*banner/i],
    ['Invitation Card', /\binvitation\s*card\b/i],
    ['Visiting Card', /\bvisiting\s*card\b/i],
    ['Printing Material', /\bprinting\s*material\b/i],
    ['Tent Material', /\btent\s*material\b/i],
    ['Sound Equipment', /\bsound\s*(?:equipment|system)\b/i],
    ['Chairs', /\bchairs?\b/i],
    ['Tables', /\btables?\b/i],
    ['Tents', /\btents?\b/i],
    ['Water', /\bwater\s*(?:jars?|cans?|supply)?\b/i],
    ['Beds', /\bbeds?\b/i],
  ]
  for (const [name, pattern] of englishKnown) {
    if (pattern.test(cleaned)) return name
  }
  return null
}

/**
 * Extract line items / supplied items from OCR or PDF text and translate the
 * descriptions into English. Never invents items when no supporting line is
 * present.
 */
export function extractBillItems(rawText) {
  const lines = String(rawText || '')
    .split(/\r?\n/)
    .map(normaliseLine)
    .filter(Boolean)
  const items = []
  const seen = new Set()
  const addItem = (name, line) => {
    const cleanName = sentenceCaseEnglish(name).slice(0, 120)
    if (!cleanName) return
    const key = cleanName.toLowerCase()
    if (seen.has(key)) return
    if (/^(?:total|subtotal|tax|gst|invoice|bill|date|amount|grand total|item|description|particulars|quantity|rate)$/i.test(cleanName)) return
    if (!/[\p{L}]{2,}/u.test(cleanName)) return
    if (NATIVE_SCRIPT_RANGE.test(cleanName)) return
    seen.add(key)
    items.push({
      name: cleanName,
      quantity: capacityFromLine(line),
      amount: amountFromLine(line),
    })
  }
  for (const line of lines) {
    if (line.length < 3 || line.length > 240) continue
    if (isExcludedItemLine(line)) continue
    const known = extractKnownItemName(line)
    if (known) {
      const isNativeOrRecognisedItem = ITEM_TERMS.some((item) =>
        item.native.some((native) => native && line.includes(native)),
      )
      if (isNativeOrRecognisedItem || hasItemEvidence(line) || /\d/.test(line)) {
        addItem(known, line)
      }
      continue
    }
    if (!hasItemEvidence(line)) continue
    const rawDescription = rawDescriptionFromLine(line)
    if (!rawDescription || !isReasonableItemDescription(rawDescription)) continue
    const translated = translatedItemName(rawDescription)
    if (translated) addItem(translated, line)
  }
  return items
}

export function extractSuppliesText(rawText) {
  return extractBillItems(rawText)
    .map((item) => item.name)
    .join(', ')
    .slice(0, 500)
}

function parseInvoiceMetadata(rawText) {
  const text = normalizeSourceText(toAsciiDigits(rawText))
  const nativeQuotation = /(?:कोटेशन|अंदाजपत्रक|અંદાજપત્ર|అంచనా|கொட்டேஷன்|ಮೌಲ್ಯಮಾಪನ|ഉദ്ധരണി|কোটেশন|ਕੋਟੇਸ਼ਨ)/i.test(text)
  const nativeWorkOrder = /(?:वर्क\s*ऑर्डर|કામ\s*ઓર્ડર|పని\s*ఆర్డర్|வேலை\s*ஆர்டர்|ಕೆಲಸದ\s*ಆದೇಶ|വർക്ക്\s*ഓർഡർ|কাজের\s*আদেশ|ਕਾਰਜ\s*ਆਦੇਸ਼)/i.test(text)
  const nativeInvoice = /(?:बिल|बीजक|इनव्हॉइस|બિલ|ઇન્વોઇસ|బిల్లు|ఇన్వాయిస్|பில்|விலைப்பட்டியல்|ಬಿಲ್|ಇನ್‌ವಾಯ್ಸ್|ബിൽ|ഇൻവോയ്സ്|বিল|চালান|ਬਿੱਲ|ਇਨਵੌਇਸ)/i.test(text)
  const documentType = /quotation|proforma|estimate|quote\b/i.test(text) || nativeQuotation
    ? 'Quotation'
    : /work\s*order/i.test(text) || nativeWorkOrder
      ? 'Work Order'
      : /tax\s*invoice|gst\s*invoice|\binvoice\b/i.test(text) || nativeInvoice
        ? 'Invoice'
        : /\bbill\b|\breceipt\b/i.test(text)
          ? 'Bill'
          : 'Document'
  let invoiceNumber = ''
  const invoiceMatch = text.match(
    /(?:invoice|bill|inv|receipt|quotation|estimate|work\s*order)\s*(?:no\.?|number|#)?\s*[:#\-]?\s*([A-Z0-9][A-Z0-9/_-]{1,30})/i,
  )
  if (invoiceMatch && /[0-9]/.test(invoiceMatch[1])) invoiceNumber = invoiceMatch[1]
  let invoiceDate = ''
  const dateMatch = text.match(
    /(\d{1,2}[\/.\-]\d{1,2}[\/.\-]\d{2,4}|\d{1,2}[- ][A-Za-z]{3,9}[- ]\d{2,4})/,
  )
  if (dateMatch) invoiceDate = dateMatch[1]
  return { documentType, invoiceNumber, invoiceDate }
}

export function translateExtractedFields(fields, context = {}) {
  const translated = { ...(fields || {}) }
  if (translated.vendorName) {
    translated.vendorName = translateVendorName(translated.vendorName)
  }
  if (translated.address) {
    translated.address = translateAddress(translated.address)
  }
  if (translated.bankName) {
    translated.bankName = translateBankName(translated.bankName)
  }
  const sourceText = context.text || ''
  const items = extractBillItems(sourceText)
  if (items.length > 0) {
    translated.suppliesText = items.map((item) => item.name).join(', ').slice(0, 500)
  } else if (translated.suppliesText) {
    translated.suppliesText = translateGeneralText(translated.suppliesText, { titleCase: true })
  }
  // Defensive: no readable native text should ever be returned to the UI.
  for (const key of ['vendorName', 'address', 'suppliesText', 'bankName', 'serviceType']) {
    if (typeof translated[key] === 'string' && NATIVE_SCRIPT_RANGE.test(translated[key])) {
      translated[key] = translateGeneralText(translated[key], { titleCase: true })
    }
  }
  const metadata = parseInvoiceMetadata(sourceText)
  if (context.rawText && context.rawText !== sourceText) {
    const rawMetadata = parseInvoiceMetadata(context.rawText)
    if (!metadata.invoiceNumber && rawMetadata.invoiceNumber) {
      metadata.invoiceNumber = rawMetadata.invoiceNumber
    }
    if (!metadata.invoiceDate && rawMetadata.invoiceDate) {
      metadata.invoiceDate = rawMetadata.invoiceDate
    }
    if (metadata.documentType === 'Document' && rawMetadata.documentType !== 'Document') {
      metadata.documentType = rawMetadata.documentType
    }
  }
  return {
    fields: translated,
    items,
    documentInfo: {
      documentType: metadata.documentType,
      invoiceNumber: metadata.invoiceNumber,
      invoiceDate: metadata.invoiceDate,
      detectedLanguage: context.detectedLanguage || detectLanguage(sourceText),
    },
  }
}
