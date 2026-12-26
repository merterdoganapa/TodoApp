package com.mea.todoapp.domain

/** Lower case and without accents, for comparing what people type: "is" is meant to find "İş". */
fun folded(text: String): String = fold(text.trim())

/** Like [folded], but every character keeps its place. */
internal fun fold(text: String): String = buildString(text.length) { for (c in text) append(fold(c)) }

private const val ACCENTED = "àáâãäåąçćčèéêëęěìíîïıłñńňòóôõöøőśşšßùúûüůűýÿźżžğёґ’`"
private const val PLAIN = "aaaaaaaccceeeeeeiiiiilnnnooooooossssuuuuuuyyzzzgег''"

internal fun fold(c: Char): Char {
    val lower = c.lowercaseChar()
    if (lower < '\u0080' && lower != '`') return lower
    val index = ACCENTED.indexOf(lower)
    return if (index < 0) lower else PLAIN[index]
}

/** The one with this name. An exact match goes before one that only sounds the same. */
fun <T> List<T>.named(name: String, nameOf: (T) -> String): T? =
    firstOrNull { nameOf(it).equals(name.trim(), ignoreCase = true) } ?: firstOrNull { folded(nameOf(it)) == folded(name) }
