package com.example.zoomiespetapp.ui.pets

import java.util.Locale

// Firestore keeps species lowercase ("dog"); the UI shows it capitalized ("Dog").
object PetSpecies {

    fun toStored(displayName: String): String = displayName.trim().lowercase(Locale.ROOT)

    fun displayName(stored: String): String =
        stored.trim().replaceFirstChar { it.titlecase(Locale.getDefault()) }
}
