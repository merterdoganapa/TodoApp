package com.mea.todoapp.domain

/** Colors for lists, tags and habits. ARGB values, readable on both light and dark surfaces. */
object Palette {
    val colors: List<Int> = listOf(
        0xFF1E9E77, 0xFF3A7BF0, 0xFF8257E5, 0xFFD9468F, 0xFFE5533D,
        0xFFEB8A1E, 0xFFC9A20A, 0xFF62A33A, 0xFF179DB0, 0xFF6C7B8B,
    ).map { it.toInt() }

    /** The same name always gets the same color. */
    fun colorFor(name: String): Int = colors[Math.floorMod(name.lowercase().hashCode(), colors.size)]

    /** A fitting emoji for a list that was made by typing its name. */
    fun emojiFor(name: String): String {
        val whole = folded(name)
        val words = whole.split(' ', '-', '_')
        fun fits(start: String) = when {
            start.startsWith("=") -> whole == start.drop(1)
            start.length <= 3 -> start in words
            else -> words.any { it.startsWith(start) }
        }
        return listWords.firstOrNull { (_, starts) -> starts.any(::fits) }?.first ?: listEmojis.first()
    }

    /**
     * In all languages of the app. Short words have to match as a whole, longer ones also with an ending.
     * After "=" is a word that has to be the only one: "para" is Turkish for money and Spanish for "for",
     * and "market" must not catch "Marketing".
     */
    private val listWords = listOf(
        "💼" to "iş ofis proje work office project arbeit büro projekt trabajo oficina proyecto travail bureau projet " +
            "lavoro ufficio progett trabalho escritório projeto работ офис проект praca biuro kerja kantor proyek",
        "🏠" to "ev evim evde home house zuhause haus casa hogar maison дом домашн dom rumah",
        "🛒" to "=market alışveriş bakkal shopping grocer einkauf compra supermercado courses spesa mercado покупк " +
            "продукты zakupy belanja",
        "🎓" to "okul ders üniversite sınav ödev school study exam schule studium uni escuela estudio universidad école " +
            "études scuola università escola estudo faculdade школ учеба учёба экзамен szkoła studia nauka sekolah " +
            "kuliah belajar",
        "💪" to "spor sağlık fitness sport health gym gesundheit deporte salud gimnasio santé palestra salute saúde " +
            "academia esporte спорт здоровье zdrowie siłownia olahraga kesehatan",
        "✈️" to "seyahat tatil gezi travel trip vacation holiday reise urlaub viaje vacaciones voyage vacances viagg " +
            "vacanz viagem férias путешеств отпуск поездк podróż wakacje liburan perjalanan",
        "💰" to "=para finans fatura banka bütçe finance bills money budget geld finanz rechnung dinero factura argent " +
            "facture soldi bollett dinheiro contas деньги финанс счета pieniądze rachunki uang keuangan tagihan",
        "📚" to "kitap okuma book reading bücher lesen libro lectura livre lecture libri lettura livro leitura книг " +
            "чтение książk czytanie buku",
        "❤️" to "aile family familie familia famille famiglia семья rodzina keluarga",
        "🍳" to "yemek tarif mutfak recipe cooking meal kochen rezept küche cocina receta cuisine recette cucina ricett " +
            "cozinha receita рецепт кухня kuchnia przepis masak resep",
        "🚗" to "araba araç car auto coche voiture macchina carro машина авто samochód =mobil",
        "💡" to "fikir idea idee ideen ideia идея идеи pomysł ide",
        "🎯" to "hedef kişisel goal personal ziel persönlich privat objetivo objectif perso obiettiv pessoal цели личн " +
            "cele osobiste tujuan pribadi",
    ).map { (emoji, words) -> emoji to folded(words).split(' ') }

    val listEmojis = listOf(
        "📋", "💼", "🏠", "🛒", "🎓", "💪", "✈️", "💰", "📚", "🎯", "🎁", "🍳",
        "🚗", "🐾", "🌱", "🎵", "🎮", "🧹", "💊", "❤️", "👶", "💡", "🔧", "📅",
    )
    val habitEmojis = listOf(
        "💧", "🏃", "📖", "🧘", "💊", "🍎", "😴", "✍️", "🚭", "💪", "🚶", "🦷",
        "🎸", "🧠", "🌅", "🥗", "🧹", "📵", "🐕", "🌱", "🙏", "💰", "🎨", "☕",
    )
}
