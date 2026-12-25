package com.ricardo.dastan.data
/** 从文件名解析书名作者：支持「书名 - 作者」「作者 - 书名」含《》、「《书名》作者」。
 *  阶段0从 DastanApp 原样移出以便单测，逻辑未改。 */
fun parseNameAuthor(raw: String): Pair<String, String> {
    val s = raw.trim()
    Regex("《(.+?)》\\s*(.*)").matchEntire(s)?.let { m ->
        val author = m.groupValues[2].trim().removePrefix("-").trim()
        return m.groupValues[1].trim() to author.ifBlank { "佚名" }
    }
    val parts = s.split(Regex("\\s+[-—–]\\s+"), limit = 2)
    if (parts.size == 2 && parts.all { it.isNotBlank() }) {
        // 含《》的一侧是书名；否则默认「书名 - 作者」
        return if (parts[1].contains("《")) parts[1].trim('《','》',' ') to parts[0].trim()
               else parts[0].trim('《','》',' ') to parts[1].trim()
    }
    return s to "佚名"
}
