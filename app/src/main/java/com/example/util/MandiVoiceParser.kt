package com.example.util

import com.example.data.model.DraftBillItem
import com.example.data.model.SabjiItemDto
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.round

enum class VoiceRateSource {
    SPOKEN_OVERRIDE,
    MASTER_LIST,
    MISSING_NEEDS_INPUT
}

data class ParsedVoiceItem(
    val itemName: String,
    val quantity: Double,
    val unit: String,
    val rate: Double,
    val rateSource: VoiceRateSource,
    val matchedMasterItem: SabjiItemDto? = null,
    val convertedFromGrams: Boolean = false
) {
    val totalPrice: Double
        get() = round(quantity * rate * 100.0) / 100.0

    fun toDraftBillItem(): DraftBillItem = DraftBillItem(
        itemName = itemName,
        quantity = quantity,
        unit = unit,
        rate = rate,
        addedByVoice = true,
        needsRateReview = rateSource == VoiceRateSource.MISSING_NEEDS_INPUT || rate <= 0.0
    )
}

/**
 * Offline client-side Hindi / Hinglish / Indian-English voice parser for Sabji Mandi billing.
 *
 * Examples supported:
 * - "5 kilo aloo, 2.5 kilo tamatar aur 500 gram mirchi"
 * - "aadha kilo pyaz aur dedh kilo gobhi"
 * - "5 kilo aloo 25 rupaye ke bhav se"
 * - "5 kg potato rate 25 and 2 peti tamatar"
 * - "सवा दो किलो भिंडी और 500 ग्राम धनिया"
 */
object MandiVoiceParser {

    // Canonical vegetable key -> known Hindi / Hinglish / Regional / English aliases
    private val vegetableAliasGroups: Map<String, List<String>> = mapOf(
        "potato" to listOf("potato", "potatoes", "aloo", "alu", "aalu", "batata", "aaloo"),
        "tomato" to listOf("tomato", "tomatoes", "tamatar", "tamaatar", "tamatr", "tamater"),
        "onion" to listOf("onion", "onions", "pyaz", "pyaaz", "piaz", "pyaj", "kanda", "kaanda"),
        "green chili" to listOf(
            "green chili", "green chilli", "chili", "chilli", "mirchi", "mirch",
            "hari mirch", "hari mirchi", "green mirchi", "hari mircha"
        ),
        "ginger" to listOf("ginger", "adrak", "adrakh", "adarak", "aale"),
        "garlic" to listOf("garlic", "lehsun", "lahsun", "lasun", "lehsan", "lahsan"),
        "coriander" to listOf("coriander", "dhaniya", "dhania", "dhanya", "hara dhaniya", "kothimbir"),
        "cauliflower" to listOf("cauliflower", "gobhi", "gobi", "phool gobhi", "ful gobhi", "phoolgobi", "phoolgobhi"),
        "cabbage" to listOf("cabbage", "patta gobhi", "band gobhi", "bandh gobhi", "patta gobi", "pattagobhi", "bandgobhi"),
        "lady finger" to listOf("lady finger", "ladyfinger", "okra", "bhindi", "bhendi"),
        "capsicum" to listOf("capsicum", "bell pepper", "shimla mirch", "shimla mirchi", "simla mirch", "shimla"),
        "lemon" to listOf("lemon", "lemons", "lime", "nimbu", "neembu", "limbu", "nibu"),
        "spinach" to listOf("spinach", "palak", "paalak"),
        "carrot" to listOf("carrot", "carrots", "gajar", "gaajar"),
        "cucumber" to listOf("cucumber", "kheera", "khira", "kakdi", "kakadi"),
        "green peas" to listOf("green peas", "peas", "matar", "mutter", "hara matar", "matar dana"),
        "brinjal" to listOf("brinjal", "eggplant", "baingan", "baigan", "bengan", "vangi"),
        "bottle gourd" to listOf("bottle gourd", "lauki", "loki", "ghiya", "dudhi"),
        "bitter gourd" to listOf("bitter gourd", "karela", "karla"),
        "radish" to listOf("radish", "mooli", "muli"),
        "pumpkin" to listOf("pumpkin", "kaddu", "kadu", "sitaphal"),
        "beans" to listOf("beans", "french beans", "green beans", "fali", "sem"),
        "mint" to listOf("mint", "pudina", "podeena"),
        "fenugreek" to listOf("fenugreek", "methi"),
        "beetroot" to listOf("beetroot", "beet", "chukandar"),
        "spring onion" to listOf("spring onion", "hara pyaz", "green onion"),
        "ridge gourd" to listOf("ridge gourd", "torai", "turai", "nenua"),
        "sweet potato" to listOf("sweet potato", "shakarkand", "shakarkandi")
    )

    // Devanagari -> Hinglish word transliteration map for hi-IN recognizer outputs
    private val devanagariReplacements: List<Pair<String, String>> = listOf(
        "पत्ता गोभी" to "patta gobhi",
        "बंद गोभी" to "bandh gobhi",
        "फूल गोभी" to "phool gobhi",
        "फूलगोभी" to "phool gobhi",
        "हरी मिर्च" to "hari mirchi",
        "शिमला मिर्च" to "shimla mirch",
        "हरा धनिया" to "hara dhaniya",
        "हरा प्याज" to "hara pyaz",
        "के भाव से" to "ke bhav se",
        "का भाव" to "ka bhav",
        "के रेट से" to "ke rate se",
        "किलोग्राम" to "kilogram",
        "किलो" to "kilo",
        "ग्राम" to "gram",
        "क्रेट" to "crate",
        "पेटी" to "peti",
        "बोरी" to "bora",
        "बोरा" to "bora",
        "कट्टा" to "katta",
        "दर्जन" to "darjan",
        "पीस" to "piece",
        "नग" to "nag",
        "रुपये" to "rupaye",
        "रुपए" to "rupaye",
        "रुपया" to "rupaye",
        "भाव" to "bhav",
        "रेट" to "rate",
        "और" to "aur",
        "तथा" to "aur",
        "आधा" to "aadha",
        "आधे" to "aadha",
        "डेढ़" to "dedh",
        "डेढ" to "dedh",
        "ढाई" to "dhai",
        "सवा" to "sawa",
        "साढ़े" to "sadhe",
        "साढे" to "sadhe",
        "पौने" to "paune",
        "पाव" to "pao",
        "एक" to "ek",
        "दो" to "do",
        "तीन" to "teen",
        "चार" to "char",
        "पांच" to "paanch",
        "पाँच" to "paanch",
        "छह" to "chhe",
        "छे" to "chhe",
        "सात" to "saat",
        "आठ" to "aath",
        "नौ" to "nau",
        "दस" to "das",
        "ग्यारह" to "gyarah",
        "बारह" to "barah",
        "पंद्रह" to "pandrah",
        "बीस" to "bees",
        "पच्चीस" to "pachees",
        "तीस" to "tees",
        "चालीस" to "chalees",
        "पचास" to "pachaas",
        "सौ" to "sau",
        "आलू" to "aloo",
        "बटाटा" to "batata",
        "टमाटर" to "tamatar",
        "प्याज" to "pyaz",
        "प्याज़" to "pyaz",
        "कांदा" to "kanda",
        "मिर्ची" to "mirchi",
        "मिर्च" to "mirchi",
        "अदरक" to "adrak",
        "लहसुन" to "lehsun",
        "धनिया" to "dhaniya",
        "गोभी" to "gobhi",
        "भिंडी" to "bhindi",
        "पालक" to "palak",
        "नींबू" to "nimbu",
        "गाजर" to "gajar",
        "खीरा" to "kheera",
        "मटर" to "matar",
        "बैंगन" to "baingan",
        "लौकी" to "lauki",
        "करेला" to "karela",
        "मूली" to "mooli",
        "कद्दू" to "kaddu",
        "पुदीना" to "pudina",
        "मेथी" to "methi",
        "तोरई" to "torai",
        "चुकंदर" to "chukandar"
    )

    private val numberWords: Map<String, Double> = mapOf(
        // Hindi / Hinglish
        "aadha" to 0.5, "adha" to 0.5, "aadhe" to 0.5, "half" to 0.5,
        "pao" to 0.25, "paav" to 0.25, "quarter" to 0.25,
        "paune" to 0.75, "pone" to 0.75,
        "sawa" to 1.25, "sava" to 1.25,
        "dedh" to 1.5, "derh" to 1.5, "ded" to 1.5,
        "dhai" to 2.5, "dhaai" to 2.5, "adai" to 2.5,
        "ek" to 1.0, "aik" to 1.0, "one" to 1.0, "a" to 1.0,
        "do" to 2.0, "two" to 2.0,
        "teen" to 3.0, "tin" to 3.0, "three" to 3.0,
        "char" to 4.0, "chaar" to 4.0, "four" to 4.0,
        "paanch" to 5.0, "panch" to 5.0, "five" to 5.0,
        "chhe" to 6.0, "che" to 6.0, "chhah" to 6.0, "six" to 6.0,
        "saat" to 7.0, "sat" to 7.0, "seven" to 7.0,
        "aath" to 8.0, "ath" to 8.0, "eight" to 8.0,
        "nau" to 9.0, "no" to 9.0, "nine" to 9.0,
        "das" to 10.0, "dus" to 10.0, "ten" to 10.0,
        "gyarah" to 11.0, "eleven" to 11.0,
        "barah" to 12.0, "baarah" to 12.0, "twelve" to 12.0,
        "terah" to 13.0, "thirteen" to 13.0,
        "chaudah" to 14.0, "fourteen" to 14.0,
        "pandrah" to 15.0, "fifteen" to 15.0,
        "solah" to 16.0, "sixteen" to 16.0,
        "satrah" to 17.0, "seventeen" to 17.0,
        "atharah" to 18.0, "eighteen" to 18.0,
        "unnees" to 19.0, "nineteen" to 19.0,
        "bees" to 20.0, "bis" to 20.0, "twenty" to 20.0,
        "pachees" to 25.0, "pachis" to 25.0, "twentyfive" to 25.0,
        "tees" to 30.0, "tis" to 30.0, "thirty" to 30.0,
        "chalees" to 40.0, "chalis" to 40.0, "forty" to 40.0,
        "pachaas" to 50.0, "pachas" to 50.0, "fifty" to 50.0,
        "saath" to 60.0, "sixty" to 60.0,
        "sattar" to 70.0, "seventy" to 70.0,
        "assi" to 80.0, "eighty" to 80.0,
        "nabbe" to 90.0, "ninety" to 90.0,
        "sau" to 100.0, "hundred" to 100.0
    )

    private val unitSynonyms: Map<String, String> = mapOf(
        "kilo" to "Kg", "kilos" to "Kg", "kg" to "Kg", "kgs" to "Kg",
        "kilogram" to "Kg", "kilograms" to "Kg", "killo" to "Kg",
        "gram" to "Gram", "grams" to "Gram", "gm" to "Gram", "gms" to "Gram", "g" to "Gram", "grm" to "Gram",
        "crate" to "Crate", "crates" to "Crate", "peti" to "Crate", "petis" to "Crate", "karet" to "Crate",
        "bora" to "Bora", "bori" to "Bora", "boras" to "Bora", "bag" to "Bora", "sack" to "Bora",
        "katta" to "Katta", "kattas" to "Katta", "katte" to "Katta",
        "darjan" to "Dozen", "darzan" to "Dozen", "dozen" to "Dozen", "dozens" to "Dozen", "doz" to "Dozen",
        "piece" to "Piece", "pieces" to "Piece", "pcs" to "Piece", "pc" to "Piece", "nag" to "Piece", "nug" to "Piece", "pis" to "Piece"
    )

    private val fillerNoiseWords = setOf(
        "ka", "ki", "ke", "ko", "se", "me", "mein", "wala", "wali",
        "de", "do", "dena", "dijiye", "chahiye", "add", "karo", "kar", "jodo",
        "bhaiya", "bhai", "ji", "please", "plz", "of", "the", "per"
    )

    private val numericTokenRegex = Regex("""^\d+(?:\.\d+)?$""")

    /**
     * Parses a spoken Hinglish/Hindi sentence into a list of structured [ParsedVoiceItem]s.
     */
    fun parseTranscript(
        rawTranscript: String,
        masterItems: List<SabjiItemDto>
    ): List<ParsedVoiceItem> {
        if (rawTranscript.isBlank()) return emptyList()

        val normalized = normalizeInput(rawTranscript)
        val rawSegments = splitIntoItemSegments(normalized)

        return rawSegments.mapNotNull { segment ->
            parseSingleSegment(segment, masterItems)
        }
    }

    internal fun normalizeInput(raw: String): String {
        // Convert Devanagari digits (०-९) directly to ASCII digits (0-9) without breaking multi-digit numbers
        var text = buildString(raw.length) {
            for (ch in raw.lowercase().trim()) {
                if (ch in '\u0966'..'\u096F') {
                    append(('0'.code + (ch.code - 0x0966)).toChar())
                } else {
                    append(ch)
                }
            }
        }

        // Transliterate common Devanagari mandi words
        for ((dev, latin) in devanagariReplacements) {
            if (text.contains(dev)) {
                text = text.replace(dev, " $latin ")
            }
        }

        // Standardize currency symbols & spacing around attached units like "5kg", "500gm", "₹25"
        text = text.replace("₹", " rupaye ")
            .replace("rs.", " rupaye ")
            .replace(Regex("""\brs\b"""), " rupaye ")
            .replace(Regex("""(\d+(?:\.\d+)?)\s*(kg|kgs|kilo|kilos|kilogram|gm|gms|gram|grams|g)\b"""), "$1 $2")
            .replace(Regex("""(\d+)\s*/\s*(\d+)""")) { match ->
                val num = match.groupValues[1].toDoubleOrNull() ?: 0.0
                val den = match.groupValues[2].toDoubleOrNull() ?: 1.0
                if (den != 0.0) (num / den).toString() else match.value
            }
            .replace(Regex("""[|•]+"""), ",")
            .replace(Regex("""\s+"""), " ")
            .trim()

        // Normalize Hindi compound fractions & word-numbers into explicit numeric tokens
        return normalizeNumberPhrases(text)
    }

    private fun normalizeNumberPhrases(text: String): String {
        val tokens = text.split(" ").filter { it.isNotBlank() }
        val out = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val clean = tokens[i].trim(',', ';')
            val suffixPunct = if (tokens[i].endsWith(",") || tokens[i].endsWith(";")) "," else ""

            val nextClean = tokens.getOrNull(i + 1)?.trim(',', ';')
            val nextNum = nextClean?.let { parseBasicNumberToken(it) }

            when {
                // "sawa do" -> 2.25, "sawa teen" -> 3.25
                (clean == "sawa" || clean == "sava") && nextNum != null && nextNum >= 1.0 -> {
                    val endPunct = if (tokens[i + 1].endsWith(",") || tokens[i + 1].endsWith(";")) "," else ""
                    out.add("${formatNum(nextNum + 0.25)}$endPunct")
                    i += 2
                }
                // "sadhe teen" / "saade char" -> 3.5 / 4.5
                (clean == "sadhe" || clean == "saade" || clean == "saadhe") && nextNum != null && nextNum >= 1.0 -> {
                    val endPunct = if (tokens[i + 1].endsWith(",") || tokens[i + 1].endsWith(";")) "," else ""
                    out.add("${formatNum(nextNum + 0.5)}$endPunct")
                    i += 2
                }
                // "paune do" -> 1.75, "paune teen" -> 2.75
                (clean == "paune" || clean == "pone") && nextNum != null && nextNum >= 1.0 -> {
                    val endPunct = if (tokens[i + 1].endsWith(",") || tokens[i + 1].endsWith(";")) "," else ""
                    out.add("${formatNum(nextNum - 0.25)}$endPunct")
                    i += 2
                }
                // "do sau" -> 200, "paanch sau" -> 500
                parseBasicNumberToken(clean) != null && nextClean == "sau" -> {
                    val base = parseBasicNumberToken(clean) ?: 1.0
                    val endPunct = if (tokens[i + 1].endsWith(",") || tokens[i + 1].endsWith(";")) "," else ""
                    out.add("${formatNum(base * 100.0)}$endPunct")
                    i += 2
                }
                // "do" can be verb "de do" at end of sentence — only convert "do" if followed by unit/item or number
                clean == "do" && (i > 0 && tokens[i - 1].trim(',', ';') == "de") -> {
                    out.add(tokens[i])
                    i += 1
                }
                // Standard single number word -> digit
                numberWords.containsKey(clean) -> {
                    out.add("${formatNum(numberWords.getValue(clean))}$suffixPunct")
                    i += 1
                }
                else -> {
                    out.add(tokens[i])
                    i += 1
                }
            }
        }
        return out.joinToString(" ")
    }

    private fun parseBasicNumberToken(token: String): Double? {
        return token.toDoubleOrNull() ?: numberWords[token]
    }

    /**
     * Splits a multi-item utterance by explicit connectors (comma, "aur", "and", "plus")
     * AND implicit pause boundaries where a new `<qty> <unit>` begins mid-sentence.
     */
    private fun splitIntoItemSegments(normalized: String): List<String> {
        val primaryParts = normalized
            .split(Regex("""[,;]+|\s+(?:aur|and|plus|tatha|phir|fir)\s+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val finalSegments = mutableListOf<String>()
        for (part in primaryParts) {
            finalSegments.addAll(splitByImplicitQtyUnitBoundaries(part))
        }
        return finalSegments
    }

    /**
     * Splits utterances spoken without commas like:
     * "5 kilo aloo 2.5 kilo tamatar 500 gram mirchi"
     * while preserving rate clauses like:
     * "5 kilo aloo 25 rupaye ke bhav se 2 kilo tamatar"
     */
    private fun splitByImplicitQtyUnitBoundaries(clause: String): List<String> {
        val tokens = clause.split(" ").filter { it.isNotBlank() }
        if (tokens.size < 4) return listOf(clause)

        val segments = mutableListOf<String>()
        val current = mutableListOf<String>()
        var seenItemWordInCurrent = false

        for (i in tokens.indices) {
            val tok = tokens[i]
            val next = tokens.getOrNull(i + 1)
            val prev = tokens.getOrNull(i - 1)

            val isNewQtyUnitStart = numericTokenRegex.matches(tok) &&
                next != null &&
                unitSynonyms.containsKey(next) &&
                prev != "rate" && prev != "bhav" && prev != "per" && prev != "@" && prev != "at"

            if (isNewQtyUnitStart && seenItemWordInCurrent && current.isNotEmpty()) {
                segments.add(current.joinToString(" "))
                current.clear()
                seenItemWordInCurrent = false
            }

            current.add(tok)

            if (!numericTokenRegex.matches(tok) &&
                !unitSynonyms.containsKey(tok) &&
                tok !in fillerNoiseWords &&
                tok !in setOf("rupaye", "rupees", "rupee", "bhav", "rate", "at", "@")
            ) {
                seenItemWordInCurrent = true
            }
        }

        if (current.isNotEmpty()) {
            segments.add(current.joinToString(" "))
        }
        return segments
    }

    private fun parseSingleSegment(
        segment: String,
        masterItems: List<SabjiItemDto>
    ): ParsedVoiceItem? {
        // 1. Extract optional spoken rate override first
        val (withoutRate, spokenRate) = extractSpokenRate(segment)

        val tokens = withoutRate
            .split(" ")
            .map { it.trim(',', ';', '.', '-', ':') }
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null

        // 2. Extract quantity & spoken unit
        var quantity: Double? = null
        var spokenUnit: String? = null
        val nameTokens = mutableListOf<String>()

        var idx = 0
        while (idx < tokens.size) {
            val tok = tokens[idx]
            val numVal = tok.toDoubleOrNull()

            if (quantity == null && numVal != null && numVal > 0.0) {
                quantity = numVal
                // Check if immediately followed by a unit
                val nextTok = tokens.getOrNull(idx + 1)
                if (nextTok != null && unitSynonyms.containsKey(nextTok)) {
                    spokenUnit = unitSynonyms.getValue(nextTok)
                    idx += 2
                    continue
                }
                idx += 1
                continue
            }

            if (spokenUnit == null && unitSynonyms.containsKey(tok)) {
                spokenUnit = unitSynonyms.getValue(tok)
                idx += 1
                continue
            }

            if (tok !in fillerNoiseWords && numVal == null) {
                nameTokens.add(tok)
            }
            idx += 1
        }

        val rawName = nameTokens.joinToString(" ").trim()
        if (rawName.isBlank()) return null

        val parsedQty = quantity ?: 1.0

        // 3. Fuzzy match against wholesaler's Supabase `items` master list
        val matchedMaster = matchMasterSabjiItem(rawName, masterItems)

        // 4. Determine unit & smart Gram -> Kg conversion when master unit is Kg
        var finalQty = parsedQty
        var finalUnit = spokenUnit ?: matchedMaster?.unit ?: "Kg"
        var convertedFromGrams = false

        if (finalUnit.equals("Gram", ignoreCase = true) &&
            matchedMaster != null &&
            matchedMaster.unit.equals("Kg", ignoreCase = true)
        ) {
            finalQty = round3(parsedQty / 1000.0)
            finalUnit = "Kg"
            convertedFromGrams = true
        }

        // 5. Auto-fill rate: spoken override > master item default_rate > 0.0 fallback
        val (finalRate, rateSource) = when {
            spokenRate != null && spokenRate >= 0.0 -> spokenRate to VoiceRateSource.SPOKEN_OVERRIDE
            matchedMaster != null && matchedMaster.defaultRate > 0.0 -> matchedMaster.defaultRate to VoiceRateSource.MASTER_LIST
            matchedMaster != null -> 0.0 to VoiceRateSource.MISSING_NEEDS_INPUT
            else -> 0.0 to VoiceRateSource.MISSING_NEEDS_INPUT
        }

        val displayName = matchedMaster?.name ?: formatFallbackItemName(rawName)

        return ParsedVoiceItem(
            itemName = displayName,
            quantity = round3(finalQty),
            unit = finalUnit,
            rate = round2(finalRate),
            rateSource = rateSource,
            matchedMasterItem = matchedMaster,
            convertedFromGrams = convertedFromGrams
        )
    }

    /**
     * Extracts optional spoken rate patterns such as:
     * - "5 kilo aloo 25 rupaye ke bhav se" -> ("5 kilo aloo", 25.0)
     * - "5 kg potato rate 25" -> ("5 kg potato", 25.0)
     * - "2 kilo tamatar @ 40" -> ("2 kilo tamatar", 40.0)
     * - "2 kilo pyaz 32 per kg" -> ("2 kilo pyaz", 32.0)
     */
    private fun extractSpokenRate(segment: String): Pair<String, Double?> {
        val patterns = listOf(
            // "rate 25", "bhav 25", "@ 25", "at 25", "price 25"
            Regex("""\b(?:rate|bhav|price|at|@)\s*(?:is|hai|of|ka|ke)?\s*(\d+(?:\.\d+)?)\s*(?:rupaye|rupees|rupee|per\s+\w+|ke\s+bhav\s*(?:se)?|ka\s+bhav|ke\s+rate\s*(?:se)?)?\b"""),
            // "25 rupaye ke bhav se", "25 rupaye", "25 rupees", "25 ka bhav", "25 ke rate se", "25 per kg"
            Regex("""\b(\d+(?:\.\d+)?)\s*(?:rupaye|rupees|rupee)(?:\s+(?:ke|ka)\s+(?:bhav|rate)(?:\s+se)?)?(?:\s+per\s+\w+)?\b"""),
            Regex("""\b(\d+(?:\.\d+)?)\s*(?:ke|ka)\s+(?:bhav|rate)(?:\s+se)?\b"""),
            Regex("""\b(\d+(?:\.\d+)?)\s*per\s+(?:kg|kilo|gram|gm|crate|peti|bora|katta|dozen|darjan|piece|nag)\b""")
        )

        for (regex in patterns) {
            val match = regex.find(segment)
            if (match != null) {
                val rateVal = match.groupValues[1].toDoubleOrNull()
                if (rateVal != null && rateVal >= 0.0) {
                    val cleaned = segment.removeRange(match.range)
                        .replace(Regex("""\s+"""), " ")
                        .trim()
                    return cleaned to rateVal
                }
            }
        }
        return segment to null
    }

    /**
     * Fuzzy matches a spoken vegetable name against the Supabase `items` master list
     * using exact match, canonical alias group lookup, and Levenshtein edit distance.
     */
    private fun matchMasterSabjiItem(
        spokenName: String,
        masterItems: List<SabjiItemDto>
    ): SabjiItemDto? {
        if (masterItems.isEmpty()) return null
        val query = spokenName.lowercase().trim()
        val queryWords = query.split(" ").filter { it.isNotBlank() }

        // 1. Direct exact or contains match in master item names (e.g. "aloo" in "Potato (Aloo)")
        masterItems.firstOrNull { item ->
            val cleanItem = item.name.lowercase()
            cleanItem == query ||
                extractNameWords(cleanItem).any { it == query } ||
                (query.length >= 4 && cleanItem.contains(query))
        }?.let { return it }

        // 2. Canonical alias group match (e.g. spoken "batata" -> canonical "potato" -> matches "Potato (Aloo)")
        val canonicalKey = findCanonicalGroup(query)
        if (canonicalKey != null) {
            val aliases = vegetableAliasGroups.getValue(canonicalKey)
            masterItems.firstOrNull { item ->
                val cleanItem = item.name.lowercase()
                aliases.any { alias ->
                    cleanItem.contains(alias) || extractNameWords(cleanItem).any { it == alias }
                }
            }?.let { return it }
        }

        // 3. Fuzzy Levenshtein match against master item tokens & alias groups
        var bestItem: SabjiItemDto? = null
        var bestDistance = Int.MAX_VALUE

        for (item in masterItems) {
            val itemTokens = extractNameWords(item.name.lowercase())
            for (qWord in queryWords) {
                if (qWord.length < 3) continue
                val maxAllowed = if (qWord.length >= 6) 2 else 1
                for (iWord in itemTokens) {
                    val dist = levenshtein(qWord, iWord)
                    if (dist <= maxAllowed && dist < bestDistance) {
                        bestDistance = dist
                        bestItem = item
                    }
                }
            }
        }

        if (bestItem != null) return bestItem

        // 4. Fuzzy match against alias dictionary then map to master item
        val fuzzyCanonical = findFuzzyCanonicalGroup(query)
        if (fuzzyCanonical != null) {
            val aliases = vegetableAliasGroups.getValue(fuzzyCanonical)
            return masterItems.firstOrNull { item ->
                val cleanItem = item.name.lowercase()
                aliases.any { alias -> cleanItem.contains(alias) }
            }
        }

        return null
    }

    private fun findCanonicalGroup(query: String): String? {
        // Check multi-word exact aliases first (e.g., "patta gobhi", "shimla mirch", "hari mirchi")
        for ((canonical, aliases) in vegetableAliasGroups) {
            if (aliases.any { it == query || (it.contains(" ") && query.contains(it)) }) {
                return canonical
            }
        }
        // Then single-word alias match
        val words = query.split(" ")
        for ((canonical, aliases) in vegetableAliasGroups) {
            if (aliases.any { alias -> words.any { it == alias } }) {
                return canonical
            }
        }
        return null
    }

    private fun findFuzzyCanonicalGroup(query: String): String? {
        if (query.length < 4) return null
        val maxAllowed = if (query.length >= 6) 2 else 1
        var bestKey: String? = null
        var bestDist = Int.MAX_VALUE
        for ((canonical, aliases) in vegetableAliasGroups) {
            for (alias in aliases) {
                if (abs(alias.length - query.length) > maxAllowed) continue
                val d = levenshtein(query, alias)
                if (d <= maxAllowed && d < bestDist) {
                    bestDist = d
                    bestKey = canonical
                }
            }
        }
        return bestKey
    }

    private fun extractNameWords(name: String): List<String> =
        name.replace(Regex("""[()/\-,]"""), " ")
            .split(" ")
            .map { it.trim() }
            .filter { it.isNotBlank() }

    private fun formatFallbackItemName(raw: String): String {
        val canonical = findCanonicalGroup(raw)
        val prettyRaw = raw.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercaseChar() }
            }
        if (canonical != null) {
            val englishTitle = canonical.split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercaseChar() } }
            return if (prettyRaw.equals(englishTitle, ignoreCase = true)) {
                englishTitle
            } else {
                "$englishTitle ($prettyRaw)"
            }
        }
        return prettyRaw
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            for (j in 0..b.length) prev[j] = curr[j]
        }
        return prev[b.length]
    }

    private fun formatNum(value: Double): String {
        return if (abs(value - value.toLong().toDouble()) < 0.0005) {
            value.toLong().toString()
        } else {
            round3(value).toString()
        }
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
    private fun round3(v: Double): Double = round(v * 1000.0) / 1000.0
}
