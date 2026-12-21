package com.hisabbook.app.ui.products

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.ui.components.CategorySelector
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.MoneyInput
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ProductImage
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.UnitSelector
import com.hisabbook.app.ui.theme.HisabSizes
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
<<<<<<< HEAD
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.components.FormSectionLabel
import com.hisabbook.app.ui.components.NoteCard
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.icons.HisabIcons

@Composable
fun ProductFormScreen(
    onDone: () -> Unit,
    viewModel: ProductFormViewModel = hiltViewModel()
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val c = HisabTheme.colors

    LaunchedEffect(s.saved) { if (s.saved) onDone() }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onImagePicked(uri)
    }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        ScreenTopBar(
            title = stringResource(if (s.isEdit) R.string.edit_product else R.string.add_product),
            onBack = onDone
        )
        if (s.loading) {
            LoadingState()
            return@Column
        }
        val unit = units.firstOrNull { it.id == s.unitId }
        val unitSymbol = unit?.symbol ?: ""

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Photo: big preview in the middle, change / remove as visible actions underneath.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ProductImage(imageName = s.imageName, fallbackText = s.name, size = 96.dp)
                Row(
                    Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CardActionButton(
                        icon = HisabIcons.Edit,
                        label = stringResource(if (s.imageName == null) R.string.add_photo else R.string.change_photo),
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        tint = c.accent
                    )
                    if (s.imageName != null) {
                        CardActionButton(
                            icon = HisabIcons.Delete,
                            label = stringResource(R.string.remove_photo),
                            onClick = viewModel::onImageRemoved,
                            tint = c.danger
                        )
                    }
                }
                if (s.imageError) {
                    Text(stringResource(R.string.image_error), style = HisabText.supporting, color = c.danger)
                }
            }

            FormSectionLabel(stringResource(R.string.form_required_section))
            PremiumTextField(
                value = s.name,
                onValueChange = viewModel::onName,
                label = stringResource(R.string.product_name),
                errorText = if (s.nameError) stringResource(R.string.product_name_error) else null
            )
            UnitSelector(
                label = stringResource(R.string.product_unit),
                selected = unit,
                units = units,
                onSelect = viewModel::onUnit,
                onCreateCustom = viewModel::createCustomUnit,
                errorText = if (s.unitError) stringResource(R.string.unit_required) else null
            )
            MoneyInput(
                value = s.selling,
                onValueChange = viewModel::onSelling,
                label = stringResource(R.string.selling_price),
                currencySymbol = currency.symbol,
                hint = if (unit != null) stringResource(R.string.price_per_unit, unitSymbol) else null,
                errorText = if (s.sellingError) stringResource(R.string.selling_price_error) else null
            )

            Spacer(Modifier.height(6.dp))
            FormSectionLabel(stringResource(R.string.form_optional_section))
            CategorySelector(
                label = stringResource(R.string.product_category),
                selectedId = s.categoryId,
                categories = categories,
                onSelect = viewModel::onCategory,
                onCreate = viewModel::createCategory
            )
            MoneyInput(
                value = s.purchase,
                onValueChange = viewModel::onPurchase,
                label = stringResource(R.string.purchase_price),
                currencySymbol = currency.symbol,
                hint = stringResource(R.string.purchase_price_hint),
                errorText = if (s.purchaseError) stringResource(R.string.amount_error) else null
            )
            if (s.isEdit) {
                Text(stringResource(R.string.price_change_note), style = HisabText.metadata, color = c.textSecondary)
                if (s.originalUnitId != null && s.unitId != s.originalUnitId) {
                    NoteCard(stringResource(R.string.unit_change_note))
                }
            }

            // Stock tracking: one card with the switch; the alert level appears inside it when tracking is on.
            PremiumCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = HisabSizes.minTouchTarget)
                        .toggleable(value = s.trackStock, role = Role.Switch, onValueChange = viewModel::onTrackStock),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(HisabIcons.Stock, null, tint = c.accent, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(R.string.track_stock),
                        style = HisabText.body,
                        color = c.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = s.trackStock,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = c.accent,
                            checkedThumbColor = c.onAccent,
                            uncheckedTrackColor = c.elevated,
                            uncheckedThumbColor = c.textSecondary,
                            uncheckedBorderColor = c.border
                        )
                    )
                }
                if (s.trackStock) {
                    PremiumTextField(
                        value = s.minStock,
                        onValueChange = viewModel::onMinStock,
                        label = stringResource(R.string.min_stock),
                        keyboardType = KeyboardType.Decimal,
                        forceLtr = true,
                        hint = if (unit != null) stringResource(R.string.min_stock_hint, unitSymbol) else null,
                        errorText = if (s.minStockError) stringResource(R.string.min_stock_error) else null,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
            PremiumTextField(
                value = s.barcode,
                onValueChange = viewModel::onBarcode,
                label = stringResource(R.string.barcode),
                forceLtr = true,
                errorText = if (s.barcodeDuplicate) stringResource(R.string.barcode_duplicate) else null
            )
            if (s.saveError) {
                Text(stringResource(R.string.save_product_error), style = HisabText.supporting, color = c.danger)
            }
            Spacer(Modifier.height(4.dp))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(c.surface)
                .border(1.dp, c.border)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SecondaryActionButton(stringResource(R.string.cancel), onDone, Modifier.weight(1f), enabled = !s.saving)
            PrimaryActionButton(stringResource(R.string.save), viewModel::save, Modifier.weight(1f), enabled = !s.saving, icon = HisabIcons.Check)
=======
<<<<<<< HEAD
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.components.FormSectionLabel
import com.hisabbook.app.ui.components.NoteCard
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.icons.HisabIcons

@Composable
fun ProductFormScreen(
    onDone: () -> Unit,
    viewModel: ProductFormViewModel = hiltViewModel()
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val c = HisabTheme.colors

    LaunchedEffect(s.saved) { if (s.saved) onDone() }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onImagePicked(uri)
    }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        ScreenTopBar(
            title = stringResource(if (s.isEdit) R.string.edit_product else R.string.add_product),
            onBack = onDone
        )
        if (s.loading) {
            LoadingState()
            return@Column
        }
        val unit = units.firstOrNull { it.id == s.unitId }
        val unitSymbol = unit?.symbol ?: ""

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Photo: big preview in the middle, change / remove as visible actions underneath.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ProductImage(imageName = s.imageName, fallbackText = s.name, size = 96.dp)
                Row(
                    Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CardActionButton(
                        icon = HisabIcons.Edit,
                        label = stringResource(if (s.imageName == null) R.string.add_photo else R.string.change_photo),
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        tint = c.accent
                    )
                    if (s.imageName != null) {
                        CardActionButton(
                            icon = HisabIcons.Delete,
                            label = stringResource(R.string.remove_photo),
                            onClick = viewModel::onImageRemoved,
                            tint = c.danger
                        )
                    }
                }
                if (s.imageError) {
                    Text(stringResource(R.string.image_error), style = HisabText.supporting, color = c.danger)
                }
            }

            FormSectionLabel(stringResource(R.string.form_required_section))
            PremiumTextField(
                value = s.name,
                onValueChange = viewModel::onName,
                label = stringResource(R.string.product_name),
                errorText = if (s.nameError) stringResource(R.string.product_name_error) else null
            )
            UnitSelector(
                label = stringResource(R.string.product_unit),
                selected = unit,
                units = units,
                onSelect = viewModel::onUnit,
                onCreateCustom = viewModel::createCustomUnit,
                errorText = if (s.unitError) stringResource(R.string.unit_required) else null
            )
            MoneyInput(
                value = s.selling,
                onValueChange = viewModel::onSelling,
                label = stringResource(R.string.selling_price),
                currencySymbol = currency.symbol,
                hint = if (unit != null) stringResource(R.string.price_per_unit, unitSymbol) else null,
                errorText = if (s.sellingError) stringResource(R.string.selling_price_error) else null
            )

            Spacer(Modifier.height(6.dp))
            FormSectionLabel(stringResource(R.string.form_optional_section))
            CategorySelector(
                label = stringResource(R.string.product_category),
                selectedId = s.categoryId,
                categories = categories,
                onSelect = viewModel::onCategory,
                onCreate = viewModel::createCategory
            )
            MoneyInput(
                value = s.purchase,
                onValueChange = viewModel::onPurchase,
                label = stringResource(R.string.purchase_price),
                currencySymbol = currency.symbol,
                hint = stringResource(R.string.purchase_price_hint),
                errorText = if (s.purchaseError) stringResource(R.string.amount_error) else null
            )
            if (s.isEdit) {
                Text(stringResource(R.string.price_change_note), style = HisabText.metadata, color = c.textSecondary)
                if (s.originalUnitId != null && s.unitId != s.originalUnitId) {
                    NoteCard(stringResource(R.string.unit_change_note))
                }
            }

            // Stock tracking: one card with the switch; the alert level appears inside it when tracking is on.
            PremiumCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = HisabSizes.minTouchTarget)
                        .toggleable(value = s.trackStock, role = Role.Switch, onValueChange = viewModel::onTrackStock),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(HisabIcons.Stock, null, tint = c.accent, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(R.string.track_stock),
                        style = HisabText.body,
                        color = c.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = s.trackStock,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = c.accent,
                            checkedThumbColor = c.onAccent,
                            uncheckedTrackColor = c.elevated,
                            uncheckedThumbColor = c.textSecondary,
                            uncheckedBorderColor = c.border
                        )
                    )
                }
                if (s.trackStock) {
                    PremiumTextField(
                        value = s.minStock,
                        onValueChange = viewModel::onMinStock,
                        label = stringResource(R.string.min_stock),
                        keyboardType = KeyboardType.Decimal,
                        forceLtr = true,
                        hint = if (unit != null) stringResource(R.string.min_stock_hint, unitSymbol) else null,
                        errorText = if (s.minStockError) stringResource(R.string.min_stock_error) else null,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
            PremiumTextField(
                value = s.barcode,
                onValueChange = viewModel::onBarcode,
                label = stringResource(R.string.barcode),
                forceLtr = true,
                errorText = if (s.barcodeDuplicate) stringResource(R.string.barcode_duplicate) else null
            )
            if (s.saveError) {
                Text(stringResource(R.string.save_product_error), style = HisabText.supporting, color = c.danger)
            }
            Spacer(Modifier.height(4.dp))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(c.surface)
                .border(1.dp, c.border)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SecondaryActionButton(stringResource(R.string.cancel), onDone, Modifier.weight(1f), enabled = !s.saving)
            PrimaryActionButton(stringResource(R.string.save), viewModel::save, Modifier.weight(1f), enabled = !s.saving, icon = HisabIcons.Check)
=======

@Composable
fun ProductFormScreen(
    onDone: () -> Unit,
    viewModel: ProductFormViewModel = hiltViewModel()
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val c = HisabTheme.colors

    LaunchedEffect(s.saved) { if (s.saved) onDone() }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onImagePicked(uri)
    }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        ScreenTopBar(
            title = stringResource(if (s.isEdit) R.string.edit_product else R.string.add_product),
            onBack = onDone
        )
        if (s.loading) {
            LoadingState()
            return@Column
        }
        val unit = units.firstOrNull { it.id == s.unitId }
        val unitSymbol = unit?.symbol ?: ""

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProductImage(imageName = s.imageName, fallbackText = s.name, size = 72.dp)
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SecondaryActionButton(
                        text = stringResource(if (s.imageName == null) R.string.add_photo else R.string.change_photo),
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                    if (s.imageName != null) {
                        SecondaryActionButton(stringResource(R.string.remove_photo), viewModel::onImageRemoved)
                    }
                }
            }
            if (s.imageError) {
                Text(
                    stringResource(R.string.image_error),
                    style = HisabText.supporting,
                    color = c.danger,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Spacer(Modifier.height(16.dp))

            PremiumTextField(
                value = s.name,
                onValueChange = viewModel::onName,
                label = stringResource(R.string.product_name),
                errorText = if (s.nameError) stringResource(R.string.product_name_error) else null
            )
            Spacer(Modifier.height(12.dp))
            CategorySelector(
                label = stringResource(R.string.product_category),
                selectedId = s.categoryId,
                categories = categories,
                onSelect = viewModel::onCategory,
                onCreate = viewModel::createCategory
            )
            Spacer(Modifier.height(12.dp))
            UnitSelector(
                label = stringResource(R.string.product_unit),
                selected = unit,
                units = units,
                onSelect = viewModel::onUnit,
                onCreateCustom = viewModel::createCustomUnit,
                errorText = if (s.unitError) stringResource(R.string.unit_required) else null
            )
            Spacer(Modifier.height(12.dp))
            MoneyInput(
                value = s.selling,
                onValueChange = viewModel::onSelling,
                label = stringResource(R.string.selling_price),
                currencySymbol = currency.symbol,
                hint = if (unit != null) stringResource(R.string.price_per_unit, unitSymbol) else null,
                errorText = if (s.sellingError) stringResource(R.string.selling_price_error) else null
            )
            Spacer(Modifier.height(12.dp))
            MoneyInput(
                value = s.purchase,
                onValueChange = viewModel::onPurchase,
                label = stringResource(R.string.purchase_price),
                currencySymbol = currency.symbol,
                hint = stringResource(R.string.purchase_price_hint),
                errorText = if (s.purchaseError) stringResource(R.string.amount_error) else null
            )
            if (s.isEdit) {
                Text(
                    stringResource(R.string.price_change_note),
                    style = HisabText.metadata,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = 8.dp)
                )
                if (s.originalUnitId != null && s.unitId != s.originalUnitId) {
                    Text(
                        stringResource(R.string.unit_change_note),
                        style = HisabText.metadata,
                        color = c.warning,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = HisabSizes.minTouchTarget)
                    .toggleable(value = s.trackStock, role = Role.Switch, onValueChange = viewModel::onTrackStock),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.track_stock),
                    style = HisabText.body,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = s.trackStock,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = c.accent,
                        checkedThumbColor = c.onAccent,
                        uncheckedTrackColor = c.elevated,
                        uncheckedThumbColor = c.textSecondary,
                        uncheckedBorderColor = c.border
                    )
                )
            }
            if (s.trackStock) {
                Spacer(Modifier.height(8.dp))
                PremiumTextField(
                    value = s.minStock,
                    onValueChange = viewModel::onMinStock,
                    label = stringResource(R.string.min_stock),
                    keyboardType = KeyboardType.Decimal,
                    forceLtr = true,
                    hint = if (unit != null) stringResource(R.string.min_stock_hint, unitSymbol) else null,
                    errorText = if (s.minStockError) stringResource(R.string.min_stock_error) else null
                )
            }
            Spacer(Modifier.height(12.dp))
            PremiumTextField(
                value = s.barcode,
                onValueChange = viewModel::onBarcode,
                label = stringResource(R.string.barcode),
                forceLtr = true,
                errorText = if (s.barcodeDuplicate) stringResource(R.string.barcode_duplicate) else null
            )
            if (s.saveError) {
                Text(
                    stringResource(R.string.save_product_error),
                    style = HisabText.supporting,
                    color = c.danger,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SecondaryActionButton(stringResource(R.string.cancel), onDone, Modifier.weight(1f), enabled = !s.saving)
            PrimaryActionButton(stringResource(R.string.save), viewModel::save, Modifier.weight(1f), enabled = !s.saving)
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
        }
    }
}
