package com.floribe2000.climbinggear.contract.inventory

/** Rules for the ids printed on the tags, for example `A12` or `042`. */
object TagIds {
    private val whitespace = Regex("""[\s\p{Z}]+""")
    private val numbers = Regex("""[0-9]+""")
    private val chunk = Regex("""[0-9]+|[^0-9]+""")
    private val separators = Regex("""[^\p{L}\p{N}]+""")

    /** Characters that text recognition mixes up, mapped to one representative. */
    private val lookalikes = mapOf('O' to '0', 'I' to '1', 'S' to '5')

    fun normalise(raw: String): String = raw.replace(whitespace, " ").trim().uppercase()

    /** Compares numbers by value, so that `A2` comes before `A10` and `A10` before `B1`. */
    val naturalOrder: Comparator<String> = Comparator(::compareNaturally)

    /**
     * Returns [count] consecutive ids for items with numbered tags, for example `A09`, `A10`, `A11`.
     *
     * The last number of the id counts up and keeps its leading zeros. Null if there is no number to count up.
     */
    fun sequence(
        first: String,
        count: Int,
    ): List<String>? {
        val start = normalise(first)
        val number = numbers.findAll(start).lastOrNull() ?: return null
        val before = start.take(number.range.first)
        val after = start.drop(number.range.last + 1)
        return generateSequence(number.value, ::increment).take(count).map { before + it + after }.toList()
    }

    /** On text, because a number on a tag can be longer than any integer type. */
    private fun increment(number: String): String {
        val nines = number.takeLastWhile { it == '9' }.length
        val zeros = "0".repeat(nines)
        if (nines == number.length) return "1$zeros"
        val digit = number[number.length - nines - 1]
        return number.dropLast(nines + 1) + (digit + 1) + zeros
    }

    /**
     * Finds ids of [known] items in recognised text. Exact matches come first, followed by ids that only match if
     * lookalike characters are treated as equal.
     */
    fun candidatesFromOcr(
        lines: List<String>,
        known: Set<String>,
    ): List<String> {
        val read = lines.flatMapTo(mutableSetOf(), ::possibleIds)
        val readLoosely = read.mapTo(mutableSetOf(), ::withoutLookalikes)
        val (exact, others) = known.partition { compact(it) in read }
        val fuzzy = others.filter { withoutLookalikes(compact(it)) in readLoosely }
        return exact.sortedWith(naturalOrder) + fuzzy.sortedWith(naturalOrder)
    }

    /** Every run of neighbouring words, because a tag can be read as `A 12` and share a line with other text. */
    private fun possibleIds(line: String): List<String> {
        val words = normalise(line).split(separators).filter { it.isNotEmpty() }
        return words.indices.flatMap { start ->
            (start + 1..minOf(words.size, start + MAX_WORDS_PER_ID)).map { end ->
                words.subList(start, end).joinToString("")
            }
        }
    }

    private fun compact(id: String): String = normalise(id).replace(separators, "")

    private fun withoutLookalikes(id: String): String = id.map { lookalikes[it] ?: it }.joinToString("")

    private fun compareNaturally(
        a: String,
        b: String,
    ): Int {
        val left = chunk.findAll(a).map { it.value }.toList()
        val right = chunk.findAll(b).map { it.value }.toList()
        val firstDifference = left.zip(right).map { (x, y) -> compareChunks(x, y) }.firstOrNull { it != 0 }
        // Ids that differ only in leading zeros must not compare as equal, or sorted sets would drop one of them.
        return firstDifference ?: compareValues(left.size, right.size).takeIf { it != 0 } ?: a.compareTo(b)
    }

    private fun compareChunks(
        a: String,
        b: String,
    ): Int {
        if (!a.first().isAsciiDigit() || !b.first().isAsciiDigit()) return a.compareTo(b)
        // Compared as text, since a number on a tag can be longer than any integer type.
        val x = a.trimStart('0')
        val y = b.trimStart('0')
        return compareValuesBy(x, y, { it.length }, { it })
    }

    private fun Char.isAsciiDigit() = this in '0'..'9'

    private const val MAX_WORDS_PER_ID = 4
}
