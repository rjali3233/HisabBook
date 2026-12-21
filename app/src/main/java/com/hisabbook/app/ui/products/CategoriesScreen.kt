package com.hisabbook.app.ui.products

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.data.db.CategoryEntity
import com.hisabbook.app.data.db.CategoryResult
import com.hisabbook.app.ui.components.ConfirmationDialog
import com.hisabbook.app.ui.components.EmptyState
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.PremiumCard
<<<<<<< HEAD
import com.hisabbook.app.ui.components.HisabDialog
import com.hisabbook.app.ui.icons.HisabIcons
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import kotlinx.coroutines.launch

/** null = dialog closed; a category = rename it; the sentinel [NEW] = create. */
private val NEW = CategoryEntity(id = -1, name = "", createdAt = 0)

@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val c = HisabTheme.colors
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var deleting by remember { mutableStateOf<CategoryEntity?>(null) }
    var notice by remember { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(title = stringResource(R.string.categories_title), onBack = onBack)
        val list = categories
        when {
            list == null -> LoadingState()
            list.isEmpty() -> EmptyState(
                title = stringResource(R.string.empty_categories_title),
                body = stringResource(R.string.empty_categories_body),
                actionText = stringResource(R.string.add_category),
                onAction = { notice = null; editing = NEW }
            )
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    notice?.let { n ->
                        item { Text(stringResource(n), style = HisabText.supporting, color = c.danger) }
                    }
                    items(list, key = { it.category.id }) { entry ->
                        PremiumCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.category.name, style = HisabText.body, color = c.textPrimary)
                                    Text(
                                        stringResource(R.string.category_product_count, entry.productCount),
                                        style = HisabText.supporting,
                                        color = c.textSecondary
                                    )
                                }
                                TextButton(onClick = { notice = null; editing = entry.category }) {
                                    Text(stringResource(R.string.rename), color = c.accent)
                                }
                                TextButton(onClick = {
                                    if (entry.productCount > 0) notice = R.string.category_in_use
                                    else { notice = null; deleting = entry.category }
                                }) {
                                    Text(stringResource(R.string.delete), color = c.danger)
                                }
                            }
                        }
                    }
                }
                PrimaryActionButton(
                    stringResource(R.string.add_category),
                    { notice = null; editing = NEW },
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        }
    }

    editing?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        var error by remember(target.id) { mutableStateOf<Int?>(null) }
        HisabDialog(
            title = stringResource(if (target.id == NEW.id) R.string.add_category else R.string.rename_category),
            onDismissRequest = { editing = null },
            confirmText = stringResource(R.string.save),
            onConfirm = {
                scope.launch {
                    val result = if (target.id == NEW.id) viewModel.add(name) else viewModel.rename(target.id, name)
                    when (result) {
                        CategoryResult.Ok -> editing = null
                        CategoryResult.Invalid -> error = R.string.category_name_error
                        CategoryResult.Duplicate, CategoryResult.InUse -> error = R.string.category_exists
                    }
                }
            },
            dismissText = stringResource(R.string.cancel),
            onDismiss = { editing = null },
            icon = HisabIcons.Edit
        ) {
            PremiumTextField(
                value = name,
                onValueChange = { name = it.take(40); error = null },
                label = stringResource(R.string.category_name),
                errorText = error?.let { stringResource(it) }
            )
        }
    }

    deleting?.let { target ->
        ConfirmationDialog(
            title = stringResource(R.string.delete_category_title),
            body = stringResource(R.string.delete_category_body, target.name),
            confirmText = stringResource(R.string.delete),
            dismissText = stringResource(R.string.cancel),
            onConfirm = {
                deleting = null
                scope.launch {
                    if (viewModel.delete(target.id) == CategoryResult.InUse) notice = R.string.category_in_use
                }
            },
            onDismiss = { deleting = null },
            destructive = true
=======
<<<<<<< HEAD
import com.hisabbook.app.ui.components.HisabDialog
import com.hisabbook.app.ui.icons.HisabIcons
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import kotlinx.coroutines.launch

/** null = dialog closed; a category = rename it; the sentinel [NEW] = create. */
private val NEW = CategoryEntity(id = -1, name = "", createdAt = 0)

@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val c = HisabTheme.colors
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var deleting by remember { mutableStateOf<CategoryEntity?>(null) }
    var notice by remember { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(title = stringResource(R.string.categories_title), onBack = onBack)
        val list = categories
        when {
            list == null -> LoadingState()
            list.isEmpty() -> EmptyState(
                title = stringResource(R.string.empty_categories_title),
                body = stringResource(R.string.empty_categories_body),
                actionText = stringResource(R.string.add_category),
                onAction = { notice = null; editing = NEW }
            )
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    notice?.let { n ->
                        item { Text(stringResource(n), style = HisabText.supporting, color = c.danger) }
                    }
                    items(list, key = { it.category.id }) { entry ->
                        PremiumCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.category.name, style = HisabText.body, color = c.textPrimary)
                                    Text(
                                        stringResource(R.string.category_product_count, entry.productCount),
                                        style = HisabText.supporting,
                                        color = c.textSecondary
                                    )
                                }
                                TextButton(onClick = { notice = null; editing = entry.category }) {
                                    Text(stringResource(R.string.rename), color = c.accent)
                                }
                                TextButton(onClick = {
                                    if (entry.productCount > 0) notice = R.string.category_in_use
                                    else { notice = null; deleting = entry.category }
                                }) {
                                    Text(stringResource(R.string.delete), color = c.danger)
                                }
                            }
                        }
                    }
                }
                PrimaryActionButton(
                    stringResource(R.string.add_category),
                    { notice = null; editing = NEW },
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        }
    }

    editing?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        var error by remember(target.id) { mutableStateOf<Int?>(null) }
        HisabDialog(
            title = stringResource(if (target.id == NEW.id) R.string.add_category else R.string.rename_category),
            onDismissRequest = { editing = null },
            confirmText = stringResource(R.string.save),
            onConfirm = {
                scope.launch {
                    val result = if (target.id == NEW.id) viewModel.add(name) else viewModel.rename(target.id, name)
                    when (result) {
                        CategoryResult.Ok -> editing = null
                        CategoryResult.Invalid -> error = R.string.category_name_error
                        CategoryResult.Duplicate, CategoryResult.InUse -> error = R.string.category_exists
                    }
                }
            },
            dismissText = stringResource(R.string.cancel),
            onDismiss = { editing = null },
            icon = HisabIcons.Edit
        ) {
            PremiumTextField(
                value = name,
                onValueChange = { name = it.take(40); error = null },
                label = stringResource(R.string.category_name),
                errorText = error?.let { stringResource(it) }
            )
        }
    }

    deleting?.let { target ->
        ConfirmationDialog(
            title = stringResource(R.string.delete_category_title),
            body = stringResource(R.string.delete_category_body, target.name),
            confirmText = stringResource(R.string.delete),
            dismissText = stringResource(R.string.cancel),
            onConfirm = {
                deleting = null
                scope.launch {
                    if (viewModel.delete(target.id) == CategoryResult.InUse) notice = R.string.category_in_use
                }
            },
            onDismiss = { deleting = null },
            destructive = true
=======
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import kotlinx.coroutines.launch

/** null = dialog closed; a category = rename it; the sentinel [NEW] = create. */
private val NEW = CategoryEntity(id = -1, name = "", createdAt = 0)

@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val c = HisabTheme.colors
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var deleting by remember { mutableStateOf<CategoryEntity?>(null) }
    var notice by remember { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(title = stringResource(R.string.categories_title), onBack = onBack)
        val list = categories
        when {
            list == null -> LoadingState()
            list.isEmpty() -> EmptyState(
                title = stringResource(R.string.empty_categories_title),
                body = stringResource(R.string.empty_categories_body),
                actionText = stringResource(R.string.add_category),
                onAction = { notice = null; editing = NEW }
            )
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    notice?.let { n ->
                        item { Text(stringResource(n), style = HisabText.supporting, color = c.danger) }
                    }
                    items(list, key = { it.category.id }) { entry ->
                        PremiumCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.category.name, style = HisabText.body, color = c.textPrimary)
                                    Text(
                                        stringResource(R.string.category_product_count, entry.productCount),
                                        style = HisabText.supporting,
                                        color = c.textSecondary
                                    )
                                }
                                TextButton(onClick = { notice = null; editing = entry.category }) {
                                    Text(stringResource(R.string.rename), color = c.accent)
                                }
                                TextButton(onClick = {
                                    if (entry.productCount > 0) notice = R.string.category_in_use
                                    else { notice = null; deleting = entry.category }
                                }) {
                                    Text(stringResource(R.string.delete), color = c.danger)
                                }
                            }
                        }
                    }
                }
                PrimaryActionButton(
                    stringResource(R.string.add_category),
                    { notice = null; editing = NEW },
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        }
    }

    editing?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        var error by remember(target.id) { mutableStateOf<Int?>(null) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = c.elevated,
            shape = RoundedCornerShape(HisabRadius.card),
            title = {
                Text(
                    stringResource(if (target.id == NEW.id) R.string.add_category else R.string.rename_category),
                    style = HisabText.sectionHeading,
                    color = c.textPrimary
                )
            },
            text = {
                PremiumTextField(
                    value = name,
                    onValueChange = { name = it.take(40); error = null },
                    label = stringResource(R.string.category_name),
                    errorText = error?.let { stringResource(it) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val result = if (target.id == NEW.id) viewModel.add(name) else viewModel.rename(target.id, name)
                        when (result) {
                            CategoryResult.Ok -> editing = null
                            CategoryResult.Invalid -> error = R.string.category_name_error
                            CategoryResult.Duplicate, CategoryResult.InUse -> error = R.string.category_exists
                        }
                    }
                }) { Text(stringResource(R.string.save), color = c.accent) }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text(stringResource(R.string.cancel), color = c.textSecondary) }
            }
        )
    }

    deleting?.let { target ->
        ConfirmationDialog(
            title = stringResource(R.string.delete_category_title),
            body = stringResource(R.string.delete_category_body, target.name),
            confirmText = stringResource(R.string.delete),
            dismissText = stringResource(R.string.cancel),
            onConfirm = {
                deleting = null
                scope.launch {
                    if (viewModel.delete(target.id) == CategoryResult.InUse) notice = R.string.category_in_use
                }
            },
            onDismiss = { deleting = null }
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
        )
    }
}
