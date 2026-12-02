package com.udistrital.reciclajeppc.ui.screens.generator

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.udistrital.reciclajeppc.core.constants.AppTexts
import com.udistrital.reciclajeppc.core.constants.Dimens
import com.udistrital.reciclajeppc.core.util.screenPadding
import com.udistrital.reciclajeppc.domain.model.*
import com.udistrital.reciclajeppc.ui.components.*
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateRequestScreen(state: CreateRequestUiState, editing: Boolean, onUpdate: (CreateRequestUiState) -> Unit,
    onSubmit: () -> Unit, onPublished: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val current by rememberUpdatedState(state)
    LaunchedEffect(state.isPublished) { if (state.isPublished) onPublished() }
    Column(Modifier.fillMaxSize().imePadding()) {
        AppTopBar(title = if (editing) AppTexts.EDIT_REQUEST else AppTexts.CREATE_TITLE, onBack = onBack)
        if (state.loading || state.isSubmitting) { CircularProgressIndicator(); return@Column }
        Column(Modifier.verticalScroll(rememberScrollState()).screenPadding(),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
            Text(AppTexts.FIELD_MATERIAL)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
                MaterialType.entries.forEach { type ->
                    val selected = type in state.quantities
                    MaterialChip(type.label, selected, {
                        onUpdate(state.copy(quantities = if (selected) state.quantities - type
                            else state.quantities + (type to QuantityInput())))
                    })
                }
            }
            state.quantities.forEach { (type, input) ->
                fun update(q: QuantityInput) = onUpdate(state.copy(quantities = state.quantities + (type to q)))
                Text(type.label, style = MaterialTheme.typography.titleMedium)
                FlowRow {
                    QuantityMode.entries.forEach { mode ->
                        MaterialChip(when (mode) {
                            QuantityMode.EXACT -> AppTexts.EXACT
                            QuantityMode.RANGE -> AppTexts.RANGE
                            QuantityMode.APPROXIMATE -> AppTexts.APPROXIMATE
                        }, input.mode == mode, { update(input.copy(mode = mode)) })
                    }
                }
                AppTextField(input.min, { update(input.copy(min = it)) },
                    if (input.mode == QuantityMode.RANGE) AppTexts.MIN_KG else "kg", keyboardType = KeyboardType.Decimal)
                if (input.mode == QuantityMode.RANGE) AppTextField(input.max, { update(input.copy(max = it)) },
                    AppTexts.MAX_KG, keyboardType = KeyboardType.Decimal)
            }
            AppTextField(state.address, { onUpdate(state.copy(address = it.take(500))) }, AppTexts.FIELD_ADDRESS)
            AppTextField(state.neighborhood, { onUpdate(state.copy(neighborhood = it.take(150))) }, AppTexts.FIELD_NEIGHBORHOOD)
            LocationButton(onResolved = { c, place ->
                onUpdate(current.copy(
                    latitude = c.latitude.toString(),
                    longitude = c.longitude.toString(),
                    address = place?.address?.take(500)?.ifBlank { null } ?: current.address,
                    neighborhood = place?.neighborhood?.take(150)?.ifBlank { null } ?: current.neighborhood
                ))
            })
            AppTextField(state.latitude, { onUpdate(state.copy(latitude = it)) }, AppTexts.LATITUDE)
            AppTextField(state.longitude, { onUpdate(state.copy(longitude = it)) }, AppTexts.LONGITUDE)
            Row { Checkbox(state.flexible, { onUpdate(state.copy(flexible = it)) }); Text(AppTexts.FLEXIBLE) }
            if (!state.flexible) {
                OutlinedButton(onClick = {
                    val now = Calendar.getInstance()
                    DatePickerDialog(ctx, { _, y, m, d ->
                        onUpdate(current.copy(date = String.format(Locale.ROOT, "%04d-%02d-%02d", y, m + 1, d)))
                    }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).apply {
                        datePicker.minDate = System.currentTimeMillis() - 1000
                    }.show()
                }) { Text(state.date.ifEmpty { AppTexts.CHOOSE_DATE }) }
                for (start in listOf(true, false)) {
                    OutlinedButton(onClick = {
                        TimePickerDialog(ctx, { _, h, m ->
                            val time = String.format(Locale.ROOT, "%02d:%02d", h, m)
                            onUpdate(if (start) current.copy(from = time) else current.copy(until = time))
                        }, 10, 0, true).show()
                    }) { Text(if (start) AppTexts.FROM + " " + state.from else AppTexts.UNTIL + " " + state.until) }
                }
            }
            AppTextField(state.notes, { onUpdate(state.copy(notes = it.take(2000))) }, AppTexts.FIELD_NOTES)
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton(if (editing) AppTexts.SAVE_CHANGES else AppTexts.PUBLISH_REQUEST, onSubmit)
        }
    }
}
