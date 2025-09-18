package com.example.apno.pos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.apno.R
import com.example.apno.data.model.Category
import com.example.apno.data.model.Order
import com.example.apno.data.model.OrderItem
import com.example.apno.data.model.Product
import com.example.apno.data.model.Topping
import com.example.apno.user.UserManager

@Composable
fun PosScreen(onNavigateToAdmin: () -> Unit) {
    val viewModel: MainViewModel = viewModel()
    val categories by viewModel.categories.collectAsState()
    val products by viewModel.products.collectAsState()
    val cartItems by viewModel.cartItems.collectAsState()
    val allToppings by viewModel.toppings.collectAsState()
    val selectedProduct by viewModel.showAddToCartDialog.collectAsState()
    val orderState by viewModel.orderState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val openOrders by viewModel.openOrders.collectAsState()
    val currencySymbol = settings?.currency?.let { if (it == "PEN") "S/" else it } ?: "S/"

    var showOpenOrdersDialog by remember { mutableStateOf(false) }
    var showSaveOrderDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(2f)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategorySelector(categories = categories, onCategorySelected = {
                        viewModel.fetchProductsForCategory(it.id)
                    })
                    if (UserManager.currentUser?.role == "admin") {
                        Button(onClick = onNavigateToAdmin) {
                            Text(stringResource(R.string.admin))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                ProductGrid(
                    products = products,
                    onProductSelected = { viewModel.onProductSelected(it) },
                    currencySymbol = currencySymbol
                )
            }
            SideCart(
                modifier = Modifier.weight(1f),
                items = cartItems,
                subtotal = viewModel.cartSubtotal,
                total = viewModel.cartTotal,
                orderState = orderState,
                currencySymbol = currencySymbol,
                onClear = { viewModel.clearCart() },
                onSave = { showSaveOrderDialog = true },
                onPay = { viewModel.showPaymentDialog() },
                onOpenOrders = { showOpenOrdersDialog = true }
            )
        }

        if (showOpenOrdersDialog) {
            OpenOrdersDialog(
                openOrders = openOrders,
                onDismiss = { showOpenOrdersDialog = false },
                onLoadOrder = {
                    viewModel.loadOpenOrder(it)
                    showOpenOrdersDialog = false
                }
            )
        }

        if (showSaveOrderDialog) {
            SaveOrderDialog(
                onDismiss = { showSaveOrderDialog = false },
                onConfirm = { tableName ->
                    viewModel.saveOpenOrder(tableName)
                    showSaveOrderDialog = false
                }
            )
        }

        if (viewModel.showPaymentDialog.collectAsState().value) {
            PaymentDialog(
                total = viewModel.cartTotal,
                currencySymbol = currencySymbol,
                onDismiss = { viewModel.dismissPaymentDialog() },
                onConfirmPayment = { paymentMethod ->
                    viewModel.finalizeOrder(paymentMethod)
                }
            )
        }

        selectedProduct?.let { product ->
            AddToCartDialog(
                product = product,
                allToppings = allToppings,
                onDismiss = { viewModel.onDialogDismiss() },
                onAddToCart = { qty, toppings ->
                    viewModel.addToCart(product, qty, toppings)
                }
            )
        }
    }
}

@Composable
fun CategorySelector(categories: List<Category>, onCategorySelected: (Category) -> Unit) {
    LazyRow {
        items(categories) { category: Category ->
            Button(
                onClick = { onCategorySelected(category) },
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Text(category.name)
            }
        }
    }
}

@Composable
fun OpenOrdersDialog(
    openOrders: List<Order>,
    onDismiss: () -> Unit,
    onLoadOrder: (Order) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.padding(16.dp)) {
            Column {
                Text(stringResource(R.string.open_orders), style = MaterialTheme.typography.headlineMedium)
                LazyColumn {
                    items(openOrders) { order ->
                        ListItem(
                            headlineContent = { Text(order.tableName) },
                            supportingContent = { Text("${stringResource(R.string.total)}: S/${order.total}") },
                            modifier = Modifier.clickable { onLoadOrder(order) }
                        )
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
fun SaveOrderDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var tableName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_order)) },
        text = {
            OutlinedTextField(
                value = tableName,
                onValueChange = { tableName = it },
                label = { Text(stringResource(R.string.table_or_customer_name)) }
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(tableName) },
                enabled = tableName.isNotBlank()
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}


@Composable
fun PaymentDialog(
    total: Double,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirmPayment: (String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = stringResource(R.string.confirm_payment), style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = "${stringResource(R.string.total)}: $currencySymbol${String.format("%.2f", total)}", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Button(onClick = { onConfirmPayment("Card") }) {
                        Text(stringResource(R.string.card))
                    }
                    Button(onClick = { onConfirmPayment("Cash") }) {
                        Text(stringResource(R.string.cash))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
fun AddToCartDialog(
    product: Product,
    allToppings: List<Topping>,
    onDismiss: () -> Unit,
    onAddToCart: (Int, List<Topping>) -> Unit
) {
    var quantity by remember { mutableStateOf(1) }
    val selectedToppings = remember { mutableStateListOf<Topping>() }

    Dialog(onDismissRequest = onDismiss) {
        Card {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = product.name, style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${stringResource(R.string.quantity)}: $quantity")
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = { if (quantity > 1) quantity-- }) { Text("-") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = { quantity++ }) { Text("+") }
                }
                Spacer(modifier = Modifier.height(16.dp))

                if (product.maxToppings > 0) {
                    Text("${stringResource(R.string.toppings)} (Seleccione hasta ${product.maxToppings})")
                    LazyColumn {
                        items(allToppings) { topping: Topping ->
                            val isChecked = selectedToppings.contains(topping)
                            val canSelectMore = selectedToppings.size < product.maxToppings
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = isChecked,
                                    enabled = isChecked || canSelectMore,
                                    onCheckedChange = {
                                        if (it) {
                                            if (canSelectMore) selectedToppings.add(topping)
                                        } else {
                                            selectedToppings.remove(topping)
                                        }
                                    }
                                )
                                Text(topping.name)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = { onAddToCart(quantity, selectedToppings.toList()) }) { Text(stringResource(R.string.add_to_cart)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductGrid(products: List<Product>, onProductSelected: (Product) -> Unit, currencySymbol: String) {
    LazyVerticalGrid(columns = GridCells.Adaptive(minSize = 128.dp)) {
        items(products) { product: Product ->
            Card(
                onClick = { onProductSelected(product) },
                modifier = Modifier.padding(4.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(text = product.name)
                    Text(text = "$currencySymbol${String.format("%.2f", product.price)}")
                }
            }
        }
    }
}

@Composable
fun SideCart(
    modifier: Modifier = Modifier,
    items: List<OrderItem>,
    subtotal: Double,
    total: Double,
    orderState: OrderState,
    currencySymbol: String,
    onClear: () -> Unit,
    onSave: () -> Unit,
    onPay: () -> Unit,
    onOpenOrders: () -> Unit
) {
    Column(
        modifier = modifier
            .padding(16.dp)
            .fillMaxHeight()
    ) {
        Text(stringResource(R.string.cart), style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(items) { item: OrderItem ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${item.qty} x ${item.name}")
                        Text("$currencySymbol${String.format("%.2f", item.subtotal)}")
                    }
                    if (item.toppings.isNotEmpty()) {
                        Column(modifier = Modifier.padding(start = 16.dp)) {
                            item.toppings.forEach { topping ->
                                Text("+ ${topping.name}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Divider()
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(R.string.subtotal))
            Text("$currencySymbol${String.format("%.2f", subtotal)}")
        }
        Spacer(modifier = Modifier.height(8.dp))
        Divider()
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(R.string.total), style = MaterialTheme.typography.headlineSmall)
            Text("$currencySymbol${String.format("%.2f", total)}", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Button(onClick = onSave) { Text(stringResource(R.string.save_order)) }
            Button(onClick = onOpenOrders) { Text(stringResource(R.string.open_orders)) }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = onPay,
            enabled = items.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
        ) {
            if (orderState is OrderState.Saving) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text(stringResource(R.string.pay))
            }
        }
        when (orderState) {
            is OrderState.Success -> {
                Text(stringResource(R.string.order_saved_successfully), color = MaterialTheme.colorScheme.primary)
            }
            is OrderState.Error -> {
                Text(orderState.message, color = MaterialTheme.colorScheme.error)
            }
            else -> {}
        }
    }
}