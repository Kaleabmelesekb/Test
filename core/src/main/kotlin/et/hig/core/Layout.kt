package et.hig.core

/** How far each paragraph is indented. Layout only; the text is shown whole. */
object Layout {
    private val numbered = Regex("^\\d{1,3}\\s*[/.]")
    private val bracketed = Regex("^\\(([a-z]|[ivx]{1,4})\\)")
    private val lettered = Regex("^([a-z]|[ivx]{1,4})\\)")
    private val roman = Regex("^[ivx]+$")

    fun indentLevels(paragraphs: List<String>): List<Int> {
        var lastLetter: Char? = null
        return paragraphs.map { p ->
            val marker = (lettered.find(p) ?: bracketed.find(p))?.groupValues?.get(1)
            when {
                numbered.containsMatchIn(p) -> {
                    lastLetter = null
                    0
                }
                marker == null -> 0
                // "i)" after "h)" is the letter i; otherwise it is roman one.
                roman.matches(marker) && !(marker.length == 1 && lastLetter == marker[0] - 1) -> 2
                else -> {
                    lastLetter = marker[0]
                    1
                }
            }
        }
    }
}
