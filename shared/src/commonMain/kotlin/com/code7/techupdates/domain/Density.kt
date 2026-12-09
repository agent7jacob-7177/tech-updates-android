package com.code7.techupdates.domain

/** How tightly story rows are packed, from Settings. [id] is the stored value. */
enum class Density(
    val id: String,
) {
    COMFORTABLE("comfortable"),
    COMPACT("compact"),
    ;

    companion object {
        /** Unknown or missing ids fall back to [COMFORTABLE]. */
        fun fromId(id: String?): Density = entries.firstOrNull { it.id == id } ?: COMFORTABLE
    }
}
