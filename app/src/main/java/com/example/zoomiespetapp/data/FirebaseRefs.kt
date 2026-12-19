package com.example.zoomiespetapp.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

object FirebaseRefs {

    const val USERS = "tbl_users"
    const val PETS = "tbl_pets"
    const val PET_POSTS = "tbl_pet_posts"
    const val POST_PHOTOS = "tbl_post_photos"
    const val POST_VIDEO_CHUNKS = "tbl_post_video_chunks"
    const val POST_LIKES = "tbl_post_likes"
    const val EVENTS = "tbl_events"
    const val TIPS = "tbl_tips"
    const val COMMENTS = "tbl_comments"

    val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
}
