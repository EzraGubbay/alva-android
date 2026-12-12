package com.ezragubbay.alva.markdown

enum class Token { Keyword, Text, Comment, Number }

data class TokenSpan(val start: Int, val end: Int, val token: Token)

private val C_LIKE =
    Regex(
        """(?<comment>//[^\n]*|/\*[\s\S]*?(?:\*/|\z))|(?<text>"(?:\\.|[^"\\\n])*"?|'(?:\\.|[^'\\\n])*'?|`(?:\\.|[^`\\])*`?)""" +
            """|(?<number>\b\d[\w.]*)|(?<word>[A-Za-z_]\w*)""",
    )
private val HASH =
    Regex(
        "(?<comment>#[^\\n]*)|(?<text>\"\"\"[\\s\\S]*?(?:\"\"\"|\\z)|'''[\\s\\S]*?(?:'''|\\z)" +
            """|"(?:\\.|[^"\\\n])*"?|'(?:\\.|[^'\\\n])*'?)|(?<number>\b\d[\w.]*)|(?<word>[A-Za-z_]\w*)""",
    )
private val SQL =
    Regex("""(?<comment>--[^\n]*)|(?<text>'(?:''|[^'])*'?)|(?<number>\b\d[\w.]*)|(?<word>[A-Za-z_]\w*)""")

private fun words(list: String): Set<String> = list.split(' ').toSet()

private val KOTLIN =
    words(
        "fun val var class object interface if else when for while do return break continue in is as null true " +
            "false this super package import private public protected internal override open data sealed enum " +
            "companion suspend inline try catch finally throw typealias by lateinit const abstract",
    )
private val JAVA =
    words(
        "class interface enum extends implements if else switch case default for while do return break continue " +
            "new null true false this super package import private public protected static final abstract void " +
            "int long double float boolean char byte short try catch finally throw throws instanceof var record",
    )
private val JS =
    words(
        "function const let var class extends if else switch case default for while do return break continue new " +
            "null undefined true false this super import export from async await try catch finally throw typeof " +
            "instanceof in of yield interface type enum implements public private protected readonly as",
    )
private val C =
    words(
        "int long double float char void short unsigned signed struct union enum typedef if else switch case " +
            "default for while do return break continue static const extern sizeof goto class namespace template " +
            "typename public private protected virtual new delete nullptr true false this using auto bool include " +
            "define",
    )
private val RUST =
    words(
        "fn let mut const static struct enum trait impl for in if else match while loop return break continue " +
            "pub use mod crate self Self super as where async await move ref dyn unsafe true false type",
    )
private val GO =
    words(
        "func var const type struct interface map chan if else switch case default for range return break " +
            "continue go defer select package import nil true false fallthrough",
    )
private val PYTHON =
    words(
        "def class if elif else for while return break continue pass import from as in is not and or None True " +
            "False lambda with try except finally raise yield global nonlocal assert async await del",
    )
private val SHELL =
    words("if then else elif fi for while do done case esac function in return exit export local echo cd set unset")
private val SQL_WORDS =
    words(
        "select from where insert into values update set delete create table drop alter join inner left right " +
            "outer on group by order having limit as and or not null primary key foreign references index distinct " +
            "union all exists in is like between case when then else end",
    )

private class Language(val pattern: Regex, val keywords: Set<String>, val ignoreCase: Boolean = false)

private val LANGUAGES: Map<String, Language> =
    buildMap {
        fun add(names: String, language: Language) = names.split(' ').forEach { put(it, language) }
        add("kotlin kt kts", Language(C_LIKE, KOTLIN))
        add("java scala groovy csharp cs dart swift", Language(C_LIKE, JAVA))
        add("javascript js jsx typescript ts tsx json", Language(C_LIKE, JS))
        add("c cpp c++ h hpp objc", Language(C_LIKE, C))
        add("rust rs", Language(C_LIKE, RUST))
        add("go golang", Language(C_LIKE, GO))
        add("python py", Language(HASH, PYTHON))
        add("bash sh zsh shell fish", Language(HASH, SHELL))
        add("yaml yml toml ruby rb r", Language(HASH, emptySet()))
        add("sql", Language(SQL, SQL_WORDS, ignoreCase = true))
    }

/** Colour runs for [code] in [language]; empty for a language Alva does not know. Runs never overlap. */
fun highlight(code: String, language: String): List<TokenSpan> {
    val lang = LANGUAGES[language.lowercase()] ?: return emptyList()
    val out = ArrayList<TokenSpan>()
    for (match in lang.pattern.findAll(code)) {
        val token =
            when {
                match.groups["comment"] != null -> Token.Comment
                match.groups["text"] != null -> Token.Text
                match.groups["number"] != null -> Token.Number
                else -> {
                    val word = if (lang.ignoreCase) match.value.lowercase() else match.value
                    if (word in lang.keywords) Token.Keyword else continue
                }
            }
        out += TokenSpan(match.range.first, match.range.last + 1, token)
    }
    return out
}
