package com.example.apno.data.model

import com.google.firebase.firestore.DocumentId

data class Customer(
    @DocumentId val id: String = "",
    val dni: String = "",
    val name: String = "",
    val points: Double = 0.0
)