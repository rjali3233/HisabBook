package com.hisabbook.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hisabbook.app.R
import com.hisabbook.app.data.db.UnitDimension
import com.hisabbook.app.data.db.UnitEntity

private fun builtInUnitNameRes(code: String?): Int? = when (code) {
    "mg" -> R.string.unit_mg
    "g" -> R.string.unit_g
    "kg" -> R.string.unit_kg
    "ton" -> R.string.unit_ton
    "ml" -> R.string.unit_ml
    "l" -> R.string.unit_l
    "piece" -> R.string.unit_piece
    "dozen" -> R.string.unit_dozen
    "packet" -> R.string.unit_packet
    "box" -> R.string.unit_box
    "bottle" -> R.string.unit_bottle
    "mm" -> R.string.unit_mm
    "cm" -> R.string.unit_cm
    "m" -> R.string.unit_m
    else -> null
}

/** Translated name for built-in units, the shopkeeper's own text for custom units. */
@Composable
fun unitDisplayName(unit: UnitEntity): String =
    builtInUnitNameRes(unit.code)?.let { stringResource(it) } ?: unit.name

@Composable
fun dimensionLabel(dimension: UnitDimension): String = stringResource(
    when (dimension) {
        UnitDimension.WEIGHT -> R.string.unit_group_weight
        UnitDimension.VOLUME -> R.string.unit_group_volume
        UnitDimension.LENGTH -> R.string.unit_group_length
        UnitDimension.COUNT -> R.string.unit_group_count
        UnitDimension.OTHER -> R.string.unit_group_other
    }
)

/** Display name for a unit as stored in a bill snapshot (code + the name it had when the bill was made). */
@Composable
fun unitSnapshotName(code: String?, name: String): String =
    builtInUnitNameRes(code)?.let { stringResource(it) } ?: name
