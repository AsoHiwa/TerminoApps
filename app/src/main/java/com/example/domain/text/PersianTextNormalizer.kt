package com.example.domain.text

import com.example.domain.calendar.DigitFormatter

/**
 * Pure Kotlin normalizer for Persian/Arabic text extracted from PDF streams and OCR engines.
 * Maps Arabic Presentation Forms-A/B (glyph-shaped PDF text) back to logical Persian Unicode letters.
 */
object PersianTextNormalizer {

    private val presentationMap: Map<Char, String> = mapOf(
        // Alef & Hamza forms
        '\uFE81' to "آ", '\uFE82' to "آ",
        '\uFE83' to "أ", '\uFE84' to "أ",
        '\uFE85' to "ؤ", '\uFE86' to "ؤ",
        '\uFE87' to "إ", '\uFE88' to "إ",
        '\uFE89' to "ئ", '\uFE8A' to "ئ", '\uFE8B' to "ئ", '\uFE8C' to "ئ",
        '\uFE8D' to "ا", '\uFE8E' to "ا",
        // Beh / Peh
        '\uFE8F' to "ب", '\uFE90' to "ب", '\uFE91' to "ب", '\uFE92' to "ب",
        '\uFB56' to "پ", '\uFB57' to "پ", '\uFB58' to "پ", '\uFB59' to "پ",
        // Teh / Teh Marbuta / Theh
        '\uFE93' to "ه", '\uFE94' to "ه",
        '\uFE95' to "ت", '\uFE96' to "ت", '\uFE97' to "ت", '\uFE98' to "ت",
        '\uFE99' to "ث", '\uFE9A' to "ث", '\uFE9B' to "ث", '\uFE9C' to "ث",
        // Jeem / Tcheh / Hah / Khah
        '\uFE9D' to "ج", '\uFE9E' to "ج", '\uFE9F' to "ج", '\uFEA0' to "ج",
        '\uFB7A' to "چ", '\uFB7B' to "چ", '\uFB7C' to "چ", '\uFB7D' to "چ",
        '\uFEA1' to "ح", '\uFEA2' to "ح", '\uFEA3' to "ح", '\uFEA4' to "ح",
        '\uFEA5' to "خ", '\uFEA6' to "خ", '\uFEA7' to "خ", '\uFEA8' to "خ",
        // Dal / Thal
        '\uFEA9' to "د", '\uFEAA' to "د",
        '\uFEAB' to "ذ", '\uFEAC' to "ذ",
        // Reh / Zain / Jeh
        '\uFEAD' to "ر", '\uFEAE' to "ر",
        '\uFEAF' to "ز", '\uFEB0' to "ز",
        '\uFB8A' to "ژ", '\uFB8B' to "ژ",
        // Seen / Sheen / Sad / Dad
        '\uFEB1' to "س", '\uFEB2' to "س", '\uFEB3' to "س", '\uFEB4' to "س",
        '\uFEB5' to "ش", '\uFEB6' to "ش", '\uFEB7' to "ش", '\uFEB8' to "ش",
        '\uFEB9' to "ص", '\uFEBA' to "ص", '\uFEBB' to "ص", '\uFEBC' to "ص",
        '\uFEBD' to "ض", '\uFEBE' to "ض", '\uFEBF' to "ض", '\uFEC0' to "ض",
        // Tah / Zah / Ain / Ghain
        '\uFEC1' to "ط", '\uFEC2' to "ط", '\uFEC3' to "ط", '\uFEC4' to "ط",
        '\uFEC5' to "ظ", '\uFEC6' to "ظ", '\uFEC7' to "ظ", '\uFEC8' to "ظ",
        '\uFEC9' to "ع", '\uFECA' to "ع", '\uFECB' to "ع", '\uFECC' to "ع",
        '\uFECD' to "غ", '\uFECE' to "غ", '\uFECF' to "غ", '\uFED0' to "غ",
        // Feh / Qaf / Kaf / Keheh / Gaf
        '\uFED1' to "ف", '\uFED2' to "ف", '\uFED3' to "ف", '\uFED4' to "ف",
        '\uFED5' to "ق", '\uFED6' to "ق", '\uFED7' to "ق", '\uFED8' to "ق",
        '\uFED9' to "ک", '\uFEDA' to "ک", '\uFEDB' to "ک", '\uFEDC' to "ک",
        '\uFB8E' to "ک", '\uFB8F' to "ک", '\uFB90' to "ک", '\uFB91' to "ک",
        '\uFB92' to "گ", '\uFB93' to "گ", '\uFB94' to "گ", '\uFB95' to "گ",
        // Lam / Meem / Noon / Heh / Waw / Yeh / Farsi Yeh
        '\uFEDD' to "ل", '\uFEDE' to "ل", '\uFEDF' to "ل", '\uFEE0' to "ل",
        '\uFEE1' to "م", '\uFEE2' to "م", '\uFEE3' to "م", '\uFEE4' to "م",
        '\uFEE5' to "ن", '\uFEE6' to "ن", '\uFEE7' to "ن", '\uFEE8' to "ن",
        '\uFEE9' to "ه", '\uFEEA' to "ه", '\uFEEB' to "ه", '\uFEEC' to "ه",
        '\uFEED' to "و", '\uFEEE' to "و",
        '\uFEEF' to "ی", '\uFEF0' to "ی",
        '\uFEF1' to "ی", '\uFEF2' to "ی", '\uFEF3' to "ی", '\uFEF4' to "ی",
        '\uFBFC' to "ی", '\uFBFD' to "ی", '\uFBFE' to "ی", '\uFBFF' to "ی",
        // Lam-Alef ligatures
        '\uFEF5' to "لآ", '\uFEF6' to "لآ",
        '\uFEF7' to "لأ", '\uFEF8' to "لأ",
        '\uFEF9' to "لإ", '\uFEFA' to "لإ",
        '\uFEFB' to "لا", '\uFEFC' to "لا",
        '\uFE80' to "ء"
    )

    fun normalizeLogicalPersian(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val mapped = presentationMap[ch]
            when {
                mapped != null -> sb.append(mapped)
                ch == 'ي' || ch == 'ى' -> sb.append('ی')
                ch == 'ك' -> sb.append('ک')
                ch == 'ة' -> sb.append('ه')
                ch in '\u064B'..'\u065F' || ch == '\u0640' -> {
                    // Strip diacritics & tatweel
                }
                else -> sb.append(ch)
            }
        }
        return sb.toString()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun normalizeDecimalAndDigits(raw: String): String {
        return DigitFormatter.normalizeToEnglishDigits(normalizeLogicalPersian(raw))
            .replace('٫', '.')
            .replace(',', '.')
            .replace('/', '.')
    }

    fun hasPersianOrArabicLetters(text: String): Boolean =
        text.any { it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFEFF' }
}
