package com.example.zoomiespetapp.ui.pets

import androidx.annotation.StringRes
import com.example.zoomiespetapp.R

object PetValidator {

    const val MAX_NAME_LENGTH = 30
    const val MAX_BREED_LENGTH = 40

    @StringRes
    fun validateName(name: String): Int? = when {
        name.isBlank() -> R.string.error_pet_name_required
        name.length > MAX_NAME_LENGTH -> R.string.error_pet_name_too_long
        else -> null
    }

    @StringRes
    fun validateSpecies(species: String, allowed: List<String>): Int? =
        if (allowed.none { it.equals(species, ignoreCase = true) }) R.string.error_species_required else null

    @StringRes
    fun validateBreed(breed: String): Int? =
        if (breed.length > MAX_BREED_LENGTH) R.string.error_breed_too_long else null
}
