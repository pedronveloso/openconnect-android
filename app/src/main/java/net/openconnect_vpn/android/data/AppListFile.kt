package net.openconnect_vpn.android.data

/** The exported app list: a text file with one package name per line. */
object AppListFile {
    private val packageName = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)*")

    fun format(packages: Collection<String>): String = packages.sorted().joinToString(separator = "") { "$it\n" }

    /** Blank lines, `#` comments and anything that cannot be a package name are skipped. */
    fun parse(text: String): Set<String> = text.removePrefix("\uFEFF")
        .lineSequence()
        .map { it.substringBefore('#').trim() }
        .filter { packageName.matches(it) }
        .toCollection(LinkedHashSet())
}
