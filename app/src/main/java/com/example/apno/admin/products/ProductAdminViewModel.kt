package com.example.apno.admin.products

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.apno.data.model.Category
import com.example.apno.data.model.Product
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.toObject
import com.google.firebase.firestore.ktx.toObjects
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class ProductAdminViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()
    private val productsCollection = db.collection("products")
    private val categoriesCollection = db.collection("categories")
    private val toppingsCollection = db.collection("toppings")

    private val _products = MutableStateFlow<List<Product>>(emptyList())
    val products = _products.asStateFlow()

    private val _categories = MutableStateFlow<List<Category>>(emptyList())
    val categories = _categories.asStateFlow()

    private val _toppings = MutableStateFlow<List<com.example.apno.data.model.Topping>>(emptyList())
    val toppings = _toppings.asStateFlow()

    private val _selectedProduct = MutableStateFlow<Product?>(null)
    val selectedProduct = _selectedProduct.asStateFlow()

    private val _saveSuccess = MutableStateFlow(false)
    val saveSuccess = _saveSuccess.asStateFlow()

    init {
        listenForProductChanges()
        fetchCategories()
        fetchToppings()
    }

    private fun listenForProductChanges() {
        productsCollection.addSnapshotListener { snapshot, e ->
            if (e != null) {
                // Handle error
                return@addSnapshotListener
            }
            _products.value = snapshot?.toObjects() ?: emptyList()
        }
    }

    private fun fetchCategories() {
        categoriesCollection.orderBy("name").addSnapshotListener { snapshot, e ->
            if (e != null) {
                // Handle error
                return@addSnapshotListener
            }
            _categories.value = snapshot?.toObjects() ?: emptyList()
        }
    }

    private fun fetchToppings() {
        toppingsCollection.orderBy("name").addSnapshotListener { snapshot, e ->
            if (e != null) {
                // Handle error
                return@addSnapshotListener
            }
            _toppings.value = snapshot?.toObjects() ?: emptyList()
        }
    }

    fun loadProduct(productId: String) {
        viewModelScope.launch {
            try {
                val snapshot = productsCollection.document(productId).get().await()
                _selectedProduct.value = snapshot.toObject<Product>()
            } catch (e: Exception) {
                // Handle error
            }
        }
    }

    fun resetSelectedProduct() {
        _selectedProduct.value = null
    }

    fun onSaveComplete() {
        _saveSuccess.value = false
    }

    fun saveProduct(product: Product) {
        viewModelScope.launch {
            try {
                if (product.id.isBlank()) {
                    // Create new product using a Map to avoid serializing the empty id
                    val productData = hashMapOf(
                        "name" to product.name,
                        "description" to product.description,
                        "price" to product.price,
                        "categoryId" to product.categoryId,
                        "imageUrl" to product.imageUrl,
                        "optionalStock" to product.optionalStock,
                        "maxToppings" to product.maxToppings
                    )
                    productsCollection.add(productData).await()
                } else {
                    // Update existing product
                    productsCollection.document(product.id).set(product).await()
                }
                _saveSuccess.value = true
            } catch (e: Exception) {
                // Handle error
            }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            try {
                productsCollection.document(productId).delete().await()
            } catch (e: Exception) {
                // Handle error
            }
        }
    }
}