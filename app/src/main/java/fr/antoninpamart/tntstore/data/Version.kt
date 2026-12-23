package fr.antoninpamart.tntstore.data

/**
 * Une version « 1.2.0 », avec ou sans `v` devant, et un suffixe facultatif
 * (« 1.2.0-beta »).
 *
 * Comparer les textes ne suffit pas : « 1.10.0 » passerait avant « 1.9.0 ».
 */
data class Version(val numbers: List<Int>, val suffix: String?) : Comparable<Version> {

    override fun compareTo(other: Version): Int {
        for (i in 0 until maxOf(numbers.size, other.numbers.size)) {
            // 1.2 et 1.2.0 sont la même version : un nombre absent vaut zéro.
            val order = numbers.getOrElse(i) { 0 }.compareTo(other.numbers.getOrElse(i) { 0 })
            if (order != 0) return order
        }
        return when {
            suffix == other.suffix -> 0
            suffix == null -> 1 // 1.2.0 est plus récente que 1.2.0-beta
            other.suffix == null -> -1
            else -> compareSuffixes(suffix, other.suffix)
        }
    }

    /** « beta.10 » dépasse « beta.9 » : on compare les nombres comme des nombres. */
    private fun compareSuffixes(a: String, b: String): Int {
        val left = chunks.findAll(a).map { it.value }.toList()
        val right = chunks.findAll(b).map { it.value }.toList()
        for ((x, y) in left.zip(right)) {
            val order = if (x[0] in '0'..'9' && y[0] in '0'..'9') {
                x.toBigInteger().compareTo(y.toBigInteger())
            } else {
                x.compareTo(y, ignoreCase = true)
            }
            if (order != 0) return order
        }
        return left.size.compareTo(right.size)
    }

    companion object {
        private val chunks = Regex("""[0-9]+|[^0-9]+""")
        private val pattern = Regex("""v?(\d{1,9}(?:\.\d{1,9})*)(?:-([^+]+))?(?:\+.*)?""")

        /** `null` si le texte n'est pas une version, par exemple « dev-12 ». */
        fun parse(text: String?): Version? {
            val match = pattern.matchEntire(text?.trim().orEmpty()) ?: return null
            return Version(
                numbers = match.groupValues[1].split('.').map(String::toInt),
                suffix = match.groupValues[2].ifEmpty { null },
            )
        }
    }
}
