package com.example.apno.data.model

import com.google.firebase.firestore.DocumentId

data class Topping(
    @DocumentId val id: String = "",
    val name: String = "",
    val active: Boolean = true
)