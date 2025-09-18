package com.example.apno.pos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.apno.data.model.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.toObjects
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed class OrderState {
    object Idle : OrderState()
    object Saving : OrderState()
    object Success : OrderState()
    data class Error(val message: String) : OrderState()
}

class MainViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val _categories = MutableStateFlow<List<Category>>(emptyList())
    val categories = _categories.asStateFlow()

    private val _products = MutableStateFlow<List<Product>>(emptyList())
    val products = _products.asStateFlow()

    private val _toppings = MutableStateFlow<List<Topping>>(emptyList())
    val toppings = _toppings.asStateFlow()

    private val _cartItems = MutableStateFlow<List<OrderItem>>(emptyList())
    val cartItems = _cartItems.asStateFlow()

    private val _showAddToCartDialog = MutableStateFlow<Product?>(null)
    val showAddToCartDialog = _showAddToCartDialog.asStateFlow()

    private val _showPaymentDialog = MutableStateFlow(false)
    val showPaymentDialog = _showPaymentDialog.asStateFlow()

    private val _orderState = MutableStateFlow<OrderState>(OrderState.Idle)
    val orderState = _orderState.asStateFlow()

    private val _settings = MutableStateFlow<Settings?>(null)
    val settings = _settings.asStateFlow()

    private val _openOrders = MutableStateFlow<List<Order>>(emptyList())
    val openOrders = _openOrders.asStateFlow()

    private val _loadedOrder = MutableStateFlow<Order?>(null)
    val loadedOrder = _loadedOrder.asStateFlow()

    val cartSubtotal: Double
        get() = _cartItems.value.sumOf { it.subtotal }

    val cartTotal: Double
        get() = cartSubtotal

    init {
        fetchCategories()
        fetchToppings()
        listenForSettings()
        listenForOpenOrders()
    }

    private fun fetchCategories() {
        db.collection("categories").orderBy("order")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    // Handle error
                    return@addSnapshotListener
                }
                val categoryList = snapshot?.toObjects(Category::class.java) ?: emptyList()
                _categories.value = categoryList
                if (categoryList.isNotEmpty() && products.value.isEmpty()) {
                    fetchProductsForCategory(categoryList.first().id)
                }
            }
    }

    fun fetchProductsForCategory(categoryId: String) {
        db.collection("products")
            .whereEqualTo("categoryId", categoryId)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    // Handle error
                    return@addSnapshotListener
                }
                _products.value = snapshot?.toObjects(Product::class.java) ?: emptyList()
            }
    }

    private fun fetchToppings() {
        db.collection("toppings").whereEqualTo("active", true)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    // Handle error
                    return@addSnapshotListener
                }
                _toppings.value = snapshot?.toObjects(Topping::class.java) ?: emptyList()
            }
    }

    private fun listenForSettings() {
        db.collection("settings").document("main")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    // Handle error
                    return@addSnapshotListener
                }
                _settings.value = snapshot?.toObject(Settings::class.java)
            }
    }

    private fun listenForOpenOrders() {
        db.collection("orders").whereEqualTo("status", "open")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    // Handle error
                    return@addSnapshotListener
                }
                _openOrders.value = snapshot?.toObjects(Order::class.java) ?: emptyList()
            }
    }

    fun onProductSelected(product: Product) {
        _showAddToCartDialog.value = product
    }

    fun onDialogDismiss() {
        _showAddToCartDialog.value = null
    }

    fun showPaymentDialog() {
        if (cartItems.value.isNotEmpty()) {
            _showPaymentDialog.value = true
        }
    }

    fun dismissPaymentDialog() {
        _showPaymentDialog.value = false
    }

    fun addToCart(product: Product, quantity: Int, selectedToppings: List<Topping>) {
        // Toppings are now free, their price is not added to the subtotal.
        val subtotal = product.price * quantity

        val newItem = OrderItem(
            productId = product.id,
            name = product.name,
            qty = quantity,
            price = product.price,
            toppings = selectedToppings,
            subtotal = subtotal
        )
        _cartItems.value = _cartItems.value + newItem
        onDialogDismiss()
    }

    fun removeFromCart(item: OrderItem) {
        _cartItems.value = _cartItems.value - item
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _orderState.value = OrderState.Idle
        _loadedOrder.value = null // Clear the loaded order when cart is cleared
    }

    fun loadOpenOrder(order: Order) {
        _cartItems.value = order.items
        _loadedOrder.value = order
    }

    fun saveOpenOrder(tableName: String) {
        viewModelScope.launch {
            val user = auth.currentUser
            if (user == null) {
                _orderState.value = OrderState.Error("User not logged in")
                return@launch
            }
            if (cartItems.value.isEmpty()) {
                _orderState.value = OrderState.Error("Cart is empty")
                return@launch
            }

            val orderToSave = (_loadedOrder.value ?: Order()).copy(
                userId = user.uid,
                items = cartItems.value,
                subtotal = cartSubtotal,
                total = cartTotal,
                status = "open",
                tableName = tableName
            )

            try {
                if (orderToSave.id.isBlank()) {
                    // New open order
                    db.collection("orders").add(orderToSave).await()
                } else {
                    // Updating an existing open order
                    db.collection("orders").document(orderToSave.id).set(orderToSave).await()
                }
                clearCart()
            } catch (e: Exception) {
                // Handle error
            }
        }
    }

    fun finalizeOrder(paymentMethod: String, customerId: String? = null) {
        viewModelScope.launch {
            dismissPaymentDialog()
            _orderState.value = OrderState.Saving
            val user = auth.currentUser
            if (user == null) {
                _orderState.value = OrderState.Error("User not logged in")
                return@launch
            }

            if (cartItems.value.isEmpty()) {
                _orderState.value = OrderState.Error("Cart is empty")
                return@launch
            }

            val finalOrder = (_loadedOrder.value ?: Order()).copy(
                userId = user.uid,
                items = cartItems.value,
                subtotal = cartSubtotal,
                tax = 0.0,
                discount = 0.0,
                total = cartTotal,
                paymentMethod = paymentMethod,
                status = "completed",
                customerId = customerId
            )

            try {
                if (finalOrder.id.isBlank()) {
                    // This case should ideally not happen if paying from an open order, but as a fallback...
                    db.collection("orders").add(finalOrder).await()
                } else {
                    db.collection("orders").document(finalOrder.id).set(finalOrder).await()
                }
                _orderState.value = OrderState.Success
                clearCart()
            } catch (e: Exception) {
                _orderState.value = OrderState.Error(e.message ?: "Failed to save order")
            }
        }
    }
}