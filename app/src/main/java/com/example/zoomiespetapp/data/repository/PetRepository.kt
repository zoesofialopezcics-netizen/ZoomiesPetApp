package com.example.zoomiespetapp.data.repository

import com.example.zoomiespetapp.data.FirebaseRefs
import com.example.zoomiespetapp.data.model.Pet
import com.example.zoomiespetapp.data.model.User
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.QuerySnapshot

class PetRepository(
    private val db: FirebaseFirestore = FirebaseRefs.db
) {

    private val pets
        get() = db.collection(FirebaseRefs.PETS)

    private val users
        get() = db.collection(FirebaseRefs.USERS)

    fun listenToUserPets(uid: String, onResult: (Result<List<Pet>>) -> Unit): ListenerRegistration =
        pets.whereEqualTo(Pet.FIELD_USER_ID, uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                } else if (snapshot != null) {
                    onResult(Result.success(snapshot.toSortedPets()))
                }
            }

    fun getUserPets(uid: String, onResult: (Result<List<Pet>>) -> Unit) {
        pets.whereEqualTo(Pet.FIELD_USER_ID, uid)
            .get()
            .addOnSuccessListener { onResult(Result.success(it.toSortedPets())) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun getPet(petId: String, onResult: (Result<Pet?>) -> Unit) {
        pets.document(petId)
            .get()
            .addOnSuccessListener { onResult(Result.success(Pet.fromSnapshot(it))) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // pet_count on the owner's profile is kept in step inside the same batch.
    fun addPet(pet: Pet, onResult: (Result<Unit>) -> Unit) {
        val petRef = pets.document()
        val data = pet.copy(petId = petRef.id).toMap()
        db.batch()
            .set(petRef, data)
            .update(users.document(pet.userId), User.FIELD_PET_COUNT, FieldValue.increment(1))
            .commit()
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun updatePet(pet: Pet, onResult: (Result<Unit>) -> Unit) {
        pets.document(pet.petId)
            .set(pet.toMap())
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun deletePet(pet: Pet, onResult: (Result<Unit>) -> Unit) {
        db.batch()
            .delete(pets.document(pet.petId))
            .update(users.document(pet.userId), User.FIELD_PET_COUNT, FieldValue.increment(-1))
            .commit()
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    private fun QuerySnapshot.toSortedPets(): List<Pet> =
        documents.mapNotNull(Pet::fromSnapshot).sortedBy { it.name.lowercase() }
}
