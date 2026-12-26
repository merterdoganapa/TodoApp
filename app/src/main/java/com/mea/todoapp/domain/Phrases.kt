package com.mea.todoapp.domain

/** The parts of a day people name instead of an hour, and the hour that is meant when they name no other. */
enum class DayPart(val hour: Int) {
    MORNING(9), NOON(12), AFTERNOON(15), EVENING(20), NIGHT(20);

    /** "7 in the evening" is 19, "2 at night" stays 2. */
    fun hourOf(spoken: Int): Int = when (this) {
        MORNING -> spoken
        NOON, AFTERNOON -> if (spoken in 1..9) spoken + 12 else spoken
        EVENING -> if (spoken in 1..11) spoken + 12 else spoken
        NIGHT -> if (spoken == 12) 0 else if (spoken in 6..11) spoken + 12 else spoken
    }
}

/**
 * How one language talks about days, times and repeats, for [QuickAddParser].
 *
 * Everything here is a regular expression for folded text (see [folded]): lower case and without accents,
 * except for "à", which tells the French and Portuguese "at" from other words. Groups must not capture.
 *
 * In the phrases, capital letters stand for the parts that carry a value:
 * `N` a number or the word for one, `E` a number in digits, `X` a unit that fits (minutes to years),
 * `W` a weekday, `L` one or more weekdays, `D` a day of the month, `O` a month, `Y` a year,
 * `H` and `M` an hour and minutes, `I` and `J` the same for the end of a stretch, `P` a part of the day,
 * `A` am or pm, `Z` "and a half" after an hour, `V` "half" before the hour that is still to come.
 */
internal class Phrases(
    val language: String,
    /** From Monday to Sunday. */
    val weekdays: List<String>,
    /** From January to December. */
    val months: List<String>,
    val minute: String,
    val hour: String,
    val day: String,
    val week: String,
    val month: String,
    val year: String,
    /** The word for one, as in "in an hour". */
    val one: String,
    val and: String,
    /** Words before a date that go away together with it, such as "on" and "by". */
    val on: String = "",
    val today: String,
    val tomorrow: String,
    val dayAfterTomorrow: String,
    val later: List<String>,
    val weekday: List<String>,
    /** The weekday of next week. */
    val nextWeekday: List<String>,
    val dayAndMonth: List<String>,
    /** "On the 15th", without a month. */
    val dayOfMonth: List<String> = emptyList(),
    val weekend: String,
    val endOfMonth: String,
    val nextWeek: String,
    val nextMonth: String,
    val everyWorkday: String,
    val everyOtherDay: String,
    val everyAmount: List<String>,
    val everyWeekday: List<String>,
    val everyUnit: List<String>,
    val everyPart: List<String>,
    /** Words for daily, weekly, monthly and yearly. */
    val adverbs: List<String> = emptyList(),
    val reminder: List<String>,
    /** In the order of [DayPart]. Empty for those the language does not have. */
    val parts: List<String>,
    /** "This evening" */
    val thisPart: List<String>,
    /** What can follow a day, such as "evening" in "tomorrow evening". */
    val partAfterDay: List<String> = listOf("P"),
    /** Times that would otherwise be taken for a duration, such as "à 15 heures". */
    val clockFirst: List<String> = emptyList(),
    val clock: List<String>,
    /** "And a half" after an hour. */
    val half: String = "",
    val halfHour: String,
    /** "For" before a duration. */
    val during: String = "",
    /** What can follow a duration. */
    val lasts: String = "",
    val from: String,
    val to: String,
    val rangeEnd: String = "",
    val ranges: List<String> = emptyList(),
    /** High, medium and low. */
    val priorities: List<String>,
) {
    companion object {
        /** Turkish case endings: "yarına", "cumaya", "15:00'te", "9'da". */
        private const val CASE = "(?:'?(?:y?[ae]|n?[dt][ae]n?))?"
        private const val TH = "(?:st|nd|rd|th)"

        fun of(language: String): Phrases? = all.firstOrNull { it.language == language }

        private val all: List<Phrases> by lazy {
            listOf(turkish, english, german, spanish, french, indonesian, italian, polish, portuguese, russian)
        }

        private val turkish = Phrases(
            language = "tr",
            weekdays = listOf("pazartesi", "sali", "carsamba", "persembe", "cuma", "cumartesi", "pazar"),
            months = listOf(
                "ocak", "subat", "mart", "nisan", "mayis", "haziran",
                "temmuz", "agustos", "eylul", "ekim", "kasim", "aralik",
            ),
            minute = "dk|dakika", hour = "saat|sa", day = "gun", week = "hafta", month = "ay", year = "yil",
            one = "bir", and = "ve",
            today = "bugun$CASE", tomorrow = "yarin$CASE", dayAfterTomorrow = "obur gun|yarindan sonra",
            later = listOf("N ?X (?:icinde|sonra(?:ya)?)"),
            weekday = listOf("(?:bu )?W(?: gunu)?$CASE"),
            nextWeekday = listOf("(?:haftaya|gelecek|onumuzdeki) W(?: gunu)?$CASE"),
            dayAndMonth = listOf("D O$CASE(?: Y)?", "O D(?:,? Y)?"),
            dayOfMonth = listOf("ayin D(?:'?s?[iu](?:n?[dt][ae]n?)?)?"),
            weekend = "(?:bu )?hafta ?sonu(?:na|nda)?", endOfMonth = "ay ?sonu(?:na|nda)?",
            nextWeek = "haftaya|(?:gelecek|onumuzdeki) hafta", nextMonth = "(?:gelecek|onumuzdeki) ay",
            everyWorkday = "her hafta ?ici|hafta ?ici her gun", everyOtherDay = "gun ?asiri",
            everyAmount = listOf("(?:her )?E ?X(?:da|de) ?bir"),
            everyWeekday = listOf("her L(?: gunu)?"), everyUnit = listOf("her ?X"),
            everyPart = listOf("her P(?:(?: saat)? H(?:[:.]M)?(?: ?[dt][ae])?$CASE)?"),
            reminder = listOf("N ?X once(?: (?:hatirlat|haber ver))?"),
            parts = listOf("sabah", "ogle(?:n|yin)", "ogleden sonra", "aksam", "gece"),
            thisPart = listOf("bu P"),
            // "Yarın akşam yemeği" is about dinner. Its second word ends in a way that shows it.
            partAfterDay = listOf("P(?! [a-z0-9]*[a-xz0-9][iu](?![a-z0-9]))"),
            clock = listOf(
                "(?:bu )?P(?: saat)? H Z", "saat H Z", "(?:bu )?P(?: saat)? H(?:[:.]M)?(?: ?[dt][ae])?$CASE",
                "(?:saat )?H:M$CASE", "saat H(?:\\.M)?$CASE",
            ),
            half = "bucuk(?:$CASE)",
            halfHour = "yarim saat", lasts = "(?:lik)?(?: (?:surer|surecek|boyunca))?",
            from = "saat", to = "ile", rangeEnd = "arasi(?:nda)?",
            priorities = listOf("yuksek", "orta", "dusuk"),
        )

        private val english = Phrases(
            language = "en",
            weekdays = listOf("mondays?", "tuesdays?", "wednesdays?", "thursdays?", "fridays?", "saturdays?", "sundays?"),
            months = listOf(
                "january|jan", "february|feb", "march|mar", "april|apr", "may", "june|jun",
                "july|jul", "august|aug", "september|sept?", "october|oct", "november|nov", "december|dec",
            ),
            minute = "minutes?|mins?", hour = "hours?|hrs?|h", day = "days?", week = "weeks?", month = "months?", year = "years?",
            one = "an?|one", and = "and", on = "on|by|until|due",
            today = "today", tomorrow = "tomorrow|tmrw", dayAfterTomorrow = "(?:the )?day after tomorrow",
            later = listOf("in N ?X", "N ?X from now"),
            weekday = listOf("(?:this )?W"), nextWeekday = listOf("next W"),
            dayAndMonth = listOf("(?:the )?D$TH?(?: of)? O(?:,? Y)?", "O (?:the )?D$TH?(?:,? Y)?"),
            dayOfMonth = listOf("on the D$TH"),
            weekend = "(?:this |the )?weekend", endOfMonth = "(?:the )?end of (?:the )?month",
            nextWeek = "next week", nextMonth = "next month",
            everyWorkday = "every (?:weekday|workday)|(?:on )?weekdays", everyOtherDay = "every (?:other|second) day",
            everyAmount = listOf("every E ?X"),
            everyWeekday = listOf("every L", "(?:on )?(?=[a-z]+days)L"), everyUnit = listOf("every X"),
            everyPart = listOf("every P"),
            adverbs = listOf("daily", "weekly", "monthly", "yearly|annually"),
            reminder = listOf("(?:remind(?: me)? )?N ?X (?:before|early|earlier|in advance)"),
            parts = listOf("mornings?", "noon", "afternoons?", "evenings?", "nights?"),
            thisPart = listOf("tonight", "this P"),
            clock = listOf(
                "(?:at )?H(?::M)?A", "(?:at )?H(?::M)? (?:in the|at) P", "P at H(?::M)?",
                "(?:at |by )?H:M", "at H(?:\\.M)?(?: o'clock)?", "at (?=noon)P",
            ),
            halfHour = "half an hour", during = "for",
            from = "from|between", to = "to|until|till|and",
            priorities = listOf("high", "medium", "low"),
        )

        private val german = Phrases(
            language = "de",
            weekdays = listOf(
                "montags?", "dienstags?", "mittwochs?", "donnerstags?", "freitags?", "(?:samstag|sonnabend)s?", "sonntags?",
            ),
            months = listOf(
                "januar|janner|jan", "februar|feb", "marz|maerz", "april|apr", "mai", "juni|jun",
                "juli|jul", "august|aug", "september|sept?", "oktober|okt", "november|nov", "dezember|dez",
            ),
            minute = "minuten?|min", hour = "stunden?|std|h",
            day = "tag(?:en?|s)?", week = "wochen?", month = "monat(?:en?|s)?", year = "jahr(?:en?|s)?",
            one = "ein(?:e[mnr]?)?", and = "und", on = "am|bis(?: zum)?|zum|fur",
            today = "heute(?: morgen)?", tomorrow = "(?<!tag )(?<!woch )morgen", dayAfterTomorrow = "ubermorgen",
            later = listOf("in N ?X"),
            weekday = listOf("(?:diese[nrs]? )?W"), nextWeekday = listOf("(?:nachste|kommende)[nrs]? W"),
            dayAndMonth = listOf("D\\.? ?O(?: Y)?"), dayOfMonth = listOf("(?:am|zum) D\\.(?! ?\\d)"),
            weekend = "(?:dieses )?wochenende", endOfMonth = "monatsende|ende des monats|ende monat",
            nextWeek = "(?:nachste|kommende)r? woche", nextMonth = "(?:nachste|kommende)[nrs]? monat",
            everyWorkday = "(?:jeden|an jedem) (?:werktag|wochentag|arbeitstag)|werktags|wochentags|unter der woche|" +
                "montags? bis freitags?",
            everyOtherDay = "jeden (?:zweiten|2\\.) tag|alle zwei tage",
            everyAmount = listOf("alle E ?X"),
            everyWeekday = listOf("jede[nmrs]? L", "(?=[a-z]+tags|mittwochs)L"), everyUnit = listOf("jede[nmrs]? X"),
            everyPart = listOf("jede[nmrs]? P"),
            adverbs = listOf("taglich", "wochentlich", "monatlich", "jahrlich"),
            reminder = listOf("(?:erinner(?:e|n|ung)?(?: mich)? )?N ?X (?:vorher|davor|fruher|zuvor)"),
            parts = listOf("morgens?|fruh|vormittags?", "mittags?", "nachmittags?", "abends?", "nachts?"),
            thisPart = listOf("heute P"),
            clock = listOf(
                "(?:um |gegen |ab )?V H(?: uhr)?(?: (?!morgen(?!s))P)?",
                "(?:um |gegen |ab )?H(?:[:.]M)? ?uhr(?: ?M)?(?: (?!morgen(?!s))P)?",
                "(?:um |gegen |ab )?H:M(?: (?!morgen(?!s))P)?", "(?:um|gegen) H(?:\\.M)?(?: (?!morgen(?!s))P)?",
            ),
            half = "halb",
            halfHour = "(?:eine )?halbe stunde", during = "fur", lasts = "(?: lang)?",
            from = "von|zwischen", to = "bis|und", rangeEnd = "uhr",
            ranges = listOf("(?:von )?H(?:[:.]M)? ?(?:bis|-|–) ?I(?:[:.]J)? ?uhr"),
            priorities = listOf("hoch", "mittel", "niedrig"),
        )

        private val spanish = Phrases(
            language = "es",
            weekdays = listOf("lunes", "martes", "miercoles", "jueves", "viernes", "sabados?", "domingos?"),
            months = listOf(
                "enero|ene", "febrero|feb", "marzo|mar", "abril|abr", "mayo|may", "junio|jun",
                "julio|jul", "agosto|ago", "septiembre|setiembre|sept?", "octubre|oct", "noviembre|nov", "diciembre|dic",
            ),
            minute = "minutos?|min", hour = "horas?|hrs?|h", day = "dias?", week = "semanas?", month = "mes(?:es)?", year = "anos?",
            one = "una?", and = "y(?: (?:los|el))?|e", on = "el|para(?: el)?|hasta(?: el)?|antes del",
            today = "hoy", tomorrow = "(?<!la )(?<!cada )(?<!esta )manana", dayAfterTomorrow = "pasado manana",
            later = listOf("(?:en|dentro de) N ?X"),
            weekday = listOf("(?:este )?W"), nextWeekday = listOf("(?:proximo|siguiente) W", "W (?:que viene|proximo)"),
            dayAndMonth = listOf("(?:dia )?D (?:de )?O(?: (?:del? )?Y)?"), dayOfMonth = listOf("dia D"),
            weekend = "(?:este )?(?:fin de semana|finde)", endOfMonth = "(?:a )?fin(?:al|ales)? del? mes",
            nextWeek = "(?:la )?(?:proxima semana|semana (?:que viene|proxima))",
            nextMonth = "(?:proximo mes|mes (?:que viene|proximo))",
            everyWorkday = "(?:todos los |los |cada )?dias? (?:laborables?|habil(?:es)?)|de lunes a viernes|entre semana",
            everyOtherDay = "un dia si y otro no|cada (?:dos dias|otro dia)|dia por medio",
            everyAmount = listOf("cada E ?X"),
            everyWeekday = listOf("(?:cada|todos los) L", "los L"), everyUnit = listOf("(?:cada|todos los|todas las) X"),
            everyPart = listOf("(?:cada|todas las|todos los|por las) P"),
            adverbs = listOf("diariamente|a diario", "semanalmente", "mensualmente", "anualmente"),
            reminder = listOf("(?:(?:recuerda|avisa|recordar)(?:me|r|rme)? )?N ?X antes"),
            parts = listOf("mananas?|madrugada", "mediodia", "tardes?", "", "noches?"),
            thisPart = listOf("est[ae] P", "hoy (?:por|a|en) la P"),
            partAfterDay = listOf("(?:(?:por la|a la|en la|de|al?) )?P"),
            clockFirst = listOf("a las? H ?(?:hrs?|h|horas?)(?: ?M)?(?: (?:de la|del|por la) P)?"),
            clock = listOf(
                "(?:a las? )?H(?::M)?A", "(?:a las? )?H Z(?: (?:de la|del|por la) P)?",
                "(?:(?:a|sobre) las? )?H(?:[:.]M)? (?:de la|del|por la) P",
                "(?:(?:a|sobre) las? )?H:M(?: ?h(?:rs?)?)?", "(?:a|sobre) las? H(?:\\.M)?(?: en punto)?", "al? (?=medio)P",
            ),
            half = "y media",
            halfHour = "media hora", during = "durante|por",
            from = "de(?: las?)?|desde(?: las?)?|entre(?: las?)?", to = "a(?: las?)?|hasta(?: las?)?|y(?: las?)?",
            ranges = listOf("(?:de|desde) las? H(?::M)? (?:a|hasta) las? I(?::J)?", "de H(?::M)? a I(?::J)? ?(?:h|horas)"),
            priorities = listOf("alta", "media", "baja"),
        )

        private val french = Phrases(
            language = "fr",
            weekdays = listOf("lundis?", "mardis?", "mercredis?", "jeudis?", "vendredis?", "samedis?", "dimanches?"),
            months = listOf(
                "janvier|janv", "fevrier|fevr?", "mars", "avril|avr", "mai", "juin",
                "juillet|juil", "aout", "septembre|sept", "octobre|oct", "novembre|nov", "decembre|dec",
            ),
            minute = "minutes?|min|mn", hour = "heures?|h",
            day = "jours?", week = "semaines?", month = "mois", year = "ans?|annees?",
            one = "une?", and = "et(?: les?)?", on = "le|pour(?: le)?|avant(?: le)?|d'ici(?: le| [aà])?|jusqu'[aà]u?",
            today = "aujourd'hui", tomorrow = "demain", dayAfterTomorrow = "apres[- ]demain",
            later = listOf("(?:dans|d'ici) N ?X"),
            weekday = listOf("(?:ce )?W"), nextWeekday = listOf("W prochain"),
            dayAndMonth = listOf("D(?:er)? O(?: Y)?"),
            weekend = "(?:ce )?week[- ]?end", endOfMonth = "(?:la )?fin (?:du|de) mois",
            nextWeek = "(?:la )?semaine prochaine", nextMonth = "mois prochain",
            everyWorkday = "(?:tous les|les|chaque) jours? (?:ouvres?|ouvrables?|de (?:la )?semaine)|en semaine|du lundi au vendredi",
            everyOtherDay = "un jour sur deux|tous les deux jours",
            everyAmount = listOf("(?:tous|toutes) les E ?X"),
            everyWeekday = listOf("(?:chaque|tous les) L", "les L"), everyUnit = listOf("(?:chaque|tous les|toutes les) X"),
            everyPart = listOf("(?:chaque|tous les|toutes les) P"),
            adverbs = listOf("quotidiennement", "hebdomadairement", "mensuellement", "annuellement"),
            reminder = listOf("(?:(?:rappel(?:er?|le[- ]moi)?|previens[- ]moi) )?N ?X (?:avant|plus tot|[aà] l'avance)"),
            parts = listOf("matins?", "midis?", "apres[- ]midis?|aprem", "soirs?", "nuits?"),
            thisPart = listOf("ce(?:t|tte)? P"),
            partAfterDay = listOf("(?:[aà] |dans l')?P"),
            clockFirst = listOf(
                "(?:[aà]|vers|pour|des) H ?(?:h|heures?)(?: ?M)?(?: Z)?(?: (?:du |de l'|de la )P)?",
                "H ?(?:h|heures?)(?: ?M)? (?:du |de l'|de la )P",
                // "2h" is a duration, "14h" an hour.
                "(?=0\\d|[89]|[12]\\d)H ?h(?: ?M)?",
            ),
            clock = listOf("(?:(?:[aà]|vers) )?H:M", "à H", "[aà] (?=midi)P"),
            half = "et demie?",
            halfHour = "(?:une )?demi[- ]heure", during = "pendant|durant",
            from = "de|entre", to = "[aà]|et|jusqu'[aà]",
            ranges = listOf("(?:(?:de|entre) )?H ?h(?:M)? ?(?:-|–|[aà]|et) ?I ?h(?:J)?"),
            priorities = listOf("haute", "moyenne", "basse"),
        )

        private val indonesian = Phrases(
            language = "id",
            weekdays = listOf("senin", "selasa", "rabu", "kamis", "jum'?at", "sabtu", "minggu").map { "(?:hari )?$it" },
            months = listOf(
                "januari|jan", "februari|feb", "maret|mar", "april|apr", "mei", "juni|jun",
                "juli|jul", "agustus|agt|agu", "september|sep", "oktober|okt", "november|nov", "desember|des",
            ),
            minute = "menit|mnt", hour = "jam", day = "hari", week = "minggu|pekan", month = "bulan", year = "tahun",
            one = "satu|se", and = "dan", on = "pada|untuk",
            today = "hari ini", tomorrow = "besok", dayAfterTomorrow = "(?:besok )?lusa",
            later = listOf("(?:dalam )?N ?X (?:lagi|kemudian|ke depan)", "dalam N ?X"),
            // "Minggu" is Sunday, but a week as well.
            weekday = listOf("(?!minggu (?:depan|ini|lagi))W(?: ini)?"),
            nextWeekday = listOf("(?!minggu depan)W(?: minggu)? depan"),
            dayAndMonth = listOf("(?:(?:tanggal|tgl) )?D O(?: Y)?"), dayOfMonth = listOf("(?:tanggal|tgl) D"),
            weekend = "akhir (?:pekan|minggu)(?: ini)?", endOfMonth = "akhir bulan(?: ini)?",
            nextWeek = "(?:minggu|pekan) depan", nextMonth = "bulan depan",
            everyWorkday = "(?:se)?tiap hari kerja", everyOtherDay = "dua hari sekali|selang sehari",
            everyAmount = listOf("(?:se)?tiap E ?X(?: sekali)?", "E ?X sekali"),
            everyWeekday = listOf("(?:se)?tiap (?!minggu(?! dan))L"), everyUnit = listOf("(?:se)?tiap X"),
            everyPart = listOf("(?:se)?tiap P"),
            reminder = listOf("(?:ingatkan(?: (?:saya|aku))? )?N ?X (?:sebelumnya|sebelum|lebih awal)"),
            parts = listOf("pagi|subuh", "siang", "sore|petang", "", "malam"),
            thisPart = listOf("(?:nanti )?P(?: hari)? ini", "nanti P"),
            clock = listOf("(?:jam|pukul) H(?:[:.]M)?(?: P)?", "H[:.]M P", "H:M"),
            halfHour = "setengah jam", during = "selama",
            from = "dari(?: (?:jam|pukul))?|jam|pukul", to = "sampai|hingga|s/d",
            ranges = listOf(
                "(?:dari )?(?:jam|pukul) H(?:[:.]M)? ?(?:-|–|sampai|hingga|s/d) ?(?:(?:jam|pukul) )?I(?:[:.]J)?",
            ),
            priorities = listOf("tinggi", "sedang", "rendah"),
        )

        private val italian = Phrases(
            language = "it",
            weekdays = listOf("lunedi", "martedi", "mercoledi", "giovedi", "venerdi", "sabat[oi]", "domenic(?:a|he)"),
            months = listOf(
                "gennaio|genn?", "febbraio|febb?", "marzo|mar", "aprile|apr", "maggio|mag", "giugno|giu",
                "luglio|lug", "agosto|ago", "settembre|sett?", "ottobre|ott", "novembre|nov", "dicembre|dic",
            ),
            minute = "minut[oi]|min", hour = "or[ae]|h", day = "giorn[oi]", week = "settiman[ae]", month = "mes[ei]", year = "ann[oi]",
            one = "un[ao']?", and = "ed?", on = "il|per(?: il)?|entro(?: il)?|di|nel",
            today = "oggi", tomorrow = "domani", dayAfterTomorrow = "dopodomani",
            later = listOf("(?:tra|fra|entro) N ?X"),
            weekday = listOf("(?:quest[oa] )?W"), nextWeekday = listOf("W prossim[oa]", "prossim[oa] W"),
            dayAndMonth = listOf("(?:l')?D[°º]? O(?: Y)?"), dayOfMonth = listOf("giorno D"),
            weekend = "(?:questo )?(?:fine settimana|week[- ]?end)", endOfMonth = "(?:a )?fine mese",
            nextWeek = "(?:la )?(?:prossima settimana|settimana prossima)", nextMonth = "prossimo mese|mese prossimo",
            everyWorkday = "(?:ogni giorno|tutti i giorni|nei giorni) (?:lavorativ[oi]|ferial[ei])|dal lunedi al venerdi",
            everyOtherDay = "a giorni alterni|un giorno si e uno no|ogni due giorni",
            everyAmount = listOf("ogni E ?X"),
            everyWeekday = listOf("ogni L", "tutt[ie] (?:i|le) L"), everyUnit = listOf("(?:ogni|tutt[ie] (?:i|le|gli)) X"),
            everyPart = listOf("(?:ogni|tutt[ie] (?:i|le)) P"),
            adverbs = listOf("quotidianamente|giornalmente", "settimanalmente", "mensilmente", "annualmente"),
            reminder = listOf("(?:(?:ricorda|avvisa)(?:mi|melo|re|rmi)? )?N ?X prima"),
            parts = listOf(
                "mattin[aeo]|stamattina|stamani", "mezzogiorno", "pomeriggi?o?", "ser[ae]|stasera", "nott[ei]|stanotte",
            ),
            thisPart = listOf("quest[ao] P", "(?=sta)P"),
            partAfterDay = listOf("(?:(?:di|nel|a) )?P"),
            clock = listOf(
                "(?:alle (?:ore )?|all'|ore |verso le )?H(?:[:.]M)?(?: Z)? (?:di|del|della) P",
                "(?:alle (?:ore )?|all'|ore |verso le )H(?:[:.]M)?(?: Z)?", "H:M", "a (?=mezzo)P",
            ),
            half = "e mezz[ao]",
            halfHour = "mezz'? ?ora", during = "per",
            from = "dalle(?: ore)?", to = "alle(?: ore)?",
            ranges = listOf("dalle (?:ore )?H(?:[:.]M)? alle (?:ore )?I(?:[:.]J)?"),
            priorities = listOf("alta", "media", "bassa"),
        )

        private val polish = Phrases(
            language = "pl",
            weekdays = listOf(
                "poniedzial(?:ek|ku|ki)", "wtor(?:ek|ku|ki)", "srod[aey]", "czwart(?:ek|ku|ki)",
                "piat(?:ek|ku|ki)", "sobot[aey]", "niedziel[aei]",
            ),
            months = listOf(
                "stycz(?:en|nia)|sty", "lut(?:y|ego)|lut", "mar(?:zec|ca)|mar", "kwie(?:cien|tnia)|kwi",
                "maja?", "czerw(?:iec|ca)|cze", "lip(?:iec|ca)|lip", "sierp(?:ien|nia)|sie",
                "wrze(?:sien|snia)|wrz", "pazdziernika?|paz", "listopada?|lis", "grud(?:zien|nia)|gru",
            ),
            minute = "minut[aey]?|min", hour = "godzin[aey]?|godz|h",
            day = "dzien|dni|dnia", week = "tydzien|tygodni[ae]?", month = "miesi(?:ac|ace|aca|ecy)", year = "roku?|lata|lat",
            // Usually left out: "za godzinę" is in an hour.
            one = "jeden|jedna|", and = "i(?: we?)?|oraz", on = "we?|na|do",
            today = "dzis(?:iaj)?", tomorrow = "jutr[oa]", dayAfterTomorrow = "pojutrze",
            later = listOf("za N ?X"),
            weekday = listOf("(?:t[eao]n? )?W"), nextWeekday = listOf("(?:nastepn|przyszl)(?:y|a|e|ej|ego) W"),
            dayAndMonth = listOf("D\\.? O(?: Y)?"),
            weekend = "(?:ten )?weekend", endOfMonth = "kon(?:iec|ca|cu) miesiaca",
            nextWeek = "(?:nastepny|przyszly)m? (?:tydzien|tygodniu)", nextMonth = "(?:nastepny|przyszly)m? miesiacu?",
            everyWorkday = "(?:w dni|w kazdy dzien|kazdy dzien|co dzien) (?:robocz[ey]|powszednie?)|od poniedzialku do piatku",
            everyOtherDay = "co (?:drugi dzien|dwa dni)",
            everyAmount = listOf("co E ?X"),
            everyWeekday = listOf("(?:co|kazd[yae]) L", "we? (?=[a-z]+(?:ki|dy|ty)(?![a-z]))L"),
            everyUnit = listOf("(?:co|kazd(?:y|a|ego|ej)) X"),
            everyPart = listOf("(?:co|kazd(?:y|a|ego|ej)) P"),
            adverbs = listOf("codziennie", "cotygodniowo", "comiesiecznie", "corocznie"),
            reminder = listOf("(?:przypomnij(?: mi)? )?(?:na )?N ?X (?:przed|wczesniej)"),
            parts = listOf(
                "ran(?:o|ek|kiem|ka)|poranek", "poludnie", "popoludni[eu]|po poludniu", "wieczor(?:em|a)?", "noc(?:y|a)?",
            ),
            thisPart = listOf("dzis(?:iaj)? (?:w )?P"),
            partAfterDay = listOf("(?:w )?P"),
            clock = listOf(
                "(?:o |kolo |przed )(?:godz(?:inie|\\.)? ?)?H(?:[:.]M)?(?: P)?", "godz(?:ina|\\.)? ?H(?:[:.]M)?(?: P)?",
                "H(?::M)? P", "H:M", "w (?=poludnie)P",
            ),
            halfHour = "pol godziny", during = "przez|na",
            from = "od|miedzy", to = "do|a",
            ranges = listOf("od H(?:[:.]M)? do I(?:[:.]J)?"),
            priorities = listOf("wysoki", "sredni", "niski"),
        )

        private val portuguese = Phrases(
            language = "pt",
            weekdays = listOf(
                // "Segunda via" is a second copy, not a Monday.
                "segundas?(?! via)(?:[- ]feiras?)?", "tercas?(?:[- ]feiras?)?", "quartas?(?:[- ]feiras?)?",
                "quintas?(?:[- ]feiras?)?", "sextas?(?:[- ]feiras?)?", "sabados?", "domingos?",
            ),
            months = listOf(
                "janeiro|jan", "fevereiro|fev", "marco|mar", "abril|abr", "maio|mai", "junho|jun",
                "julho|jul", "agosto|ago", "setembro|set", "outubro|out", "novembro|nov", "dezembro|dez",
            ),
            minute = "minutos?|min", hour = "horas?|hrs?|h", day = "dias?", week = "semanas?", month = "mes(?:es)?", year = "anos?",
            one = "uma?", and = "e(?: (?:n?[ao]s?|aos?))?", on = "n[ao]|em|para(?: [ao])?|pra|ate(?: [ao])?",
            today = "hoje", tomorrow = "amanha", dayAfterTomorrow = "depois de amanha",
            later = listOf("(?:em|daqui a|dentro de) N ?X"),
            weekday = listOf("(?:n?est[ae] )?W"), nextWeekday = listOf("proxim[ao] W", "W que vem"),
            dayAndMonth = listOf("(?:dia )?D[°º]? (?:de )?O(?: (?:de )?Y)?"), dayOfMonth = listOf("dia D"),
            weekend = "(?:n?este )?(?:fim de semana|fds)", endOfMonth = "(?:fim|final) do mes",
            nextWeek = "proxima semana|semana que vem", nextMonth = "proximo mes|mes que vem",
            everyWorkday = "(?:(?:todos os|nos|em) )?dias (?:uteis|de semana)|de segunda a sexta(?:-feira)?",
            everyOtherDay = "dia sim,? dia nao|a cada dois dias",
            everyAmount = listOf("(?:a )?cada E ?X"),
            everyWeekday = listOf("(?:tod[ao]s?(?: [ao]s)?|cada) L", "(?:[aà]s|aos) (?=[a-z]+s)L"),
            everyUnit = listOf("(?:tod[ao]s?(?: [ao]s)?|(?:a )?cada) X"),
            everyPart = listOf("(?:tod[ao]s?(?: [ao]s)?|cada) P"),
            adverbs = listOf("diariamente", "semanalmente", "mensalmente", "anualmente"),
            reminder = listOf("(?:(?:me )?(?:lembr|avis)(?:e|a|ar)(?:[- ]me)? )?N ?X antes"),
            parts = listOf("manhas?|madrugada", "meio[- ]dia", "tardes?", "", "noites?"),
            thisPart = listOf("hoje (?:[aà]|de) P", "est[ae] P"),
            partAfterDay = listOf("(?:(?:[aà]|de|pela|ao) )?P"),
            clockFirst = listOf(
                "(?:[aà]s?|pelas) H ?(?:h|horas?)(?: ?M)?(?: Z)?(?: da P)?", "H ?(?:h|horas?)(?: ?M)? da P",
                "(?=0\\d|[89]|[12]\\d)H ?h(?: ?M)?",
            ),
            clock = listOf(
                "(?:às|pelas) H Z(?: da P)?", "(?:(?:[aà]s|pelas) )?H:M(?: ?h)?(?: da P)?", "(?:(?:[aà]s|pelas) )?H da P",
                "(?:às|pelas) H", "ao (?=meio)P",
            ),
            half = "e meia",
            halfHour = "meia hora", during = "por|durante",
            from = "das?|entre(?: [aà]s)?", to = "[aà]s?|ate(?: [aà]s)?|e(?: [aà]s)?",
            ranges = listOf("(?:das? )?H ?h(?:M)? ?(?:-|–|[aà]s|ate(?: [aà]s)?) ?I ?h(?:J)?", "das H(?::M)? às I(?::J)?"),
            priorities = listOf("alta", "media", "baixa"),
        )

        private val russian = Phrases(
            language = "ru",
            weekdays = listOf(
                "понедельник(?:а|у|ам)?", "вторник(?:а|у|ам)?", "сред(?:а|у|ы|е|ам)", "четверг(?:а|у|ам)?",
                "пятниц(?:а|у|ы|е|ам)", "суббот(?:а|у|ы|е|ам)", "воскресень(?:е|я|ю|ям)",
            ),
            months = listOf(
                "январ[ья]|янв", "феврал[ья]|фев", "марта?|мар", "апрел[ья]|апр", "ма[йя]", "июн[ья]",
                "июл[ья]", "августа?|авг", "сентябр[ья]|сент?", "октябр[ья]|окт", "ноябр[ья]|ноя", "декабр[ья]|дек",
            ),
            minute = "минут[ауы]?|мин", hour = "час(?:а|ов)?|ч",
            day = "день|дня|дней", week = "недел[яюиье]", month = "месяц(?:а|ев)?", year = "года?|лет",
            // Usually left out: "через час" is in an hour.
            one = "один|одну|", and = "и(?: (?:во?|по))?", on = "во?|ко?|до|на",
            today = "сегодня", tomorrow = "завтра", dayAfterTomorrow = "послезавтра",
            later = listOf("через N ?X"),
            weekday = listOf("(?:эт(?:от|у|о) )?W"), nextWeekday = listOf("следующ(?:ий|ую|ее|его|ей) W"),
            dayAndMonth = listOf("D(?:-?(?:го|о?е))? O(?: Y(?: г(?:ода?)?)?)?"), dayOfMonth = listOf("D(?:-?(?:го|о?е))? числа"),
            weekend = "(?:эт(?:и|их) )?выходны[ехм]", endOfMonth = "кон(?:ец|це|ца|цу) месяца",
            nextWeek = "следующ(?:ая|ей|ую) недел[яею]", nextMonth = "следующ(?:ий|ем|его) месяц[еа]?",
            everyWorkday = "каждый (?:будний|рабочий) день|(?:по|в) (?:будням|будни|рабочим дням|рабочие дни)|" +
                "с понедельника по пятницу",
            everyOtherDay = "через день|каждый второй день",
            everyAmount = listOf("кажд(?:ые|ый|ую) E ?X", "раз в E ?X"),
            everyWeekday = listOf("кажд(?:ый|ую|ое) L", "по L"), everyUnit = listOf("(?:кажд(?:ый|ую|ое)|раз в) X"),
            everyPart = listOf("кажд(?:ый|ую|ое) P"),
            adverbs = listOf("ежедневно", "еженедельно", "ежемесячно", "ежегодно"),
            reminder = listOf("напомни(?:ть)?(?: мне)? за N ?X(?: до)?", "за N ?X (?:до|раньше|заранее)"),
            parts = listOf("утр(?:о|а|ом|у)", "полдень", "дн(?:я|ем)", "вечер(?:а|ом|у)?", "ноч(?:и|ью|ь)"),
            thisPart = listOf("сегодня P"),
            clockFirst = listOf(
                "(?:(?:в|к|около) )?H ?(?:ч|час(?:а|ов)?) P",
                "(?:в|к|около) H ?(?:ч|час(?:а|ов)?)(?: ?M ?мин(?:ут[аы]?)?)?",
            ),
            clock = listOf("(?:(?:в|к|около|с) )?H:M(?: P)?", "(?:в|к|около) H P", "H (?!дн)P", "в H(?:\\.M)?", "в (?=полдень)P"),
            halfHour = "полчаса", during = "на|в течение",
            from = "со?|от", to = "до|по",
            ranges = listOf("с H(?::M)? до I(?::J)?(?: ?(?:ч|час(?:а|ов)?))?"),
            priorities = listOf("высокий", "средний", "низкий"),
        )
    }
}
