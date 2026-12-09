package com.example.blocbeta

/** Input is the journal's newest-first database order. No sample data is generated. */
internal fun featuredClimb(climbs: List<Climb>): Climb? {
    val withPhoto = climbs.filter { !it.photoName.isNullOrBlank() }
    return withPhoto.firstOrNull { it.status == "In progress" } ?: withPhoto.firstOrNull()
}
