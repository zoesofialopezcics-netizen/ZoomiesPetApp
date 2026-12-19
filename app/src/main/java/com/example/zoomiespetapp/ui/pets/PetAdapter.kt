package com.example.zoomiespetapp.ui.pets

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.Pet
import com.example.zoomiespetapp.ui.common.Base64ImageLoader

class PetAdapter(
    private val onPetClick: (Pet) -> Unit
) : ListAdapter<Pet, PetAdapter.PetViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PetViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_pet, parent, false)
        return PetViewHolder(view)
    }

    override fun onBindViewHolder(holder: PetViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class PetViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivPhoto: ImageView = itemView.findViewById(R.id.iv_pet_photo)
        private val tvName: TextView = itemView.findViewById(R.id.tv_pet_name)
        private val tvDetails: TextView = itemView.findViewById(R.id.tv_pet_details)

        fun bind(pet: Pet) {
            Base64ImageLoader.load(ivPhoto, pet.photoData)
            tvName.text = pet.name

            val species = PetSpecies.displayName(pet.species)
            tvDetails.text = if (pet.breed.isBlank()) {
                species
            } else {
                itemView.context.getString(R.string.pet_species_breed, species, pet.breed)
            }

            itemView.setOnClickListener { onPetClick(pet) }
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<Pet>() {
            override fun areItemsTheSame(oldItem: Pet, newItem: Pet) = oldItem.petId == newItem.petId
            override fun areContentsTheSame(oldItem: Pet, newItem: Pet) = oldItem == newItem
        }
    }
}
