package com.example.apno.data.model

import com.google.firebase.firestore.DocumentId

data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val categoryId: String = "",
    val price: Double = 0.0,
    val description: String = "",
    val imageUrl: String? = null,
    val optionalStock: Int? = null,
    val maxToppings: Int = 0
)