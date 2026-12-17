package io.github.kashish1809.geoimage.data

/** An extra line on the stamp that the user writes, such as "Project: Office Tower". */
data class CustomField(val label: String, val value: String, val enabled: Boolean = true) {

    /** The line as drawn on the stamp, or "" when there's nothing to show. */
    val line: String
        get() = when {
            !enabled || value.isBlank() -> ""
            label.isBlank() -> value.trim()
            else -> "${label.trim()}: ${value.trim()}"
        }

    companion object {
        /** More lines than this would push the address off a phone-sized stamp. */
        const val MAX = 5
        const val MAX_LENGTH = 60

        /** Ready-made names the user can tap instead of typing. */
        val SUGGESTED_LABELS = listOf("Project", "Site", "Employee ID", "Client", "Job no.")

        /** One field to a line: label, value and 1 or 0 for on or off, split by tabs. */
        fun encode(fields: List<CustomField>): String = fields.joinToString("\n") { f ->
            listOf(clean(f.label), clean(f.value), if (f.enabled) "1" else "0").joinToString("\t")
        }

        fun decode(text: String?): List<CustomField> = text.orEmpty()
            .split('\n')
            .filter { it.isNotBlank() }
            .mapNotNull { row ->
                val parts = row.split('\t')
                if (parts.size < 2) null else CustomField(parts[0], parts[1], parts.getOrNull(2) != "0")
            }
            .take(MAX)

        /** Tabs and line breaks would split a field in two when it is read back. */
        private fun clean(text: String) = text.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')
    }
}
