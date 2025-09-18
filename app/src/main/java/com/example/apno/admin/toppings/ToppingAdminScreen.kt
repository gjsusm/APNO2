package com.example.apno.admin.toppings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.apno.R
import com.example.apno.data.model.Topping

@Composable
fun ToppingAdminScreen() {
    val viewModel: ToppingAdminViewModel = viewModel()
    val toppings by viewModel.toppings.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    var selectedTopping by remember { mutableStateOf<Topping?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = {
                selectedTopping = null
                showDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_topping))
            }
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding)) {
            items(toppings) { topping ->
                ListItem(
                    headlineContent = { Text(topping.name) },
                    trailingContent = {
                        Row {
                            IconButton(onClick = {
                                selectedTopping = topping
                                showDialog = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit_topping))
                            }
                            IconButton(onClick = { viewModel.deleteTopping(topping.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.clear))
                            }
                        }
                    }
                )
            }
        }

        if (showDialog) {
            ToppingEditDialog(
                topping = selectedTopping,
                onDismiss = { showDialog = false },
                onConfirm = { name ->
                    if (selectedTopping == null) {
                        viewModel.addTopping(name)
                    } else {
                        viewModel.updateTopping(selectedTopping!!.copy(name = name))
                    }
                    showDialog = false
                }
            )
        }
    }
}

@Composable
fun ToppingEditDialog(
    topping: Topping?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(topping?.name ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (topping == null) stringResource(R.string.add_topping) else stringResource(R.string.edit_topping)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.topping_name)) }
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}