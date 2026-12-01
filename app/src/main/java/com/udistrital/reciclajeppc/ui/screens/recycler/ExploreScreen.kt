package com.udistrital.reciclajeppc.ui.screens.recycler

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.udistrital.reciclajeppc.domain.model.Coordinates
import com.udistrital.reciclajeppc.ui.components.LocationButton
import androidx.compose.ui.Modifier
import com.udistrital.reciclajeppc.core.constants.AppTexts
import com.udistrital.reciclajeppc.core.constants.Dimens
import com.udistrital.reciclajeppc.core.util.pluralize
import com.udistrital.reciclajeppc.core.util.screenPadding
import com.udistrital.reciclajeppc.domain.model.MaterialType
import com.udistrital.reciclajeppc.ui.components.AppTopBar
import com.udistrital.reciclajeppc.ui.components.EmptyState
import com.udistrital.reciclajeppc.ui.components.MaterialChip
import com.udistrital.reciclajeppc.ui.components.MessagesAction
import com.udistrital.reciclajeppc.ui.components.RequestCard
import com.udistrital.reciclajeppc.ui.components.icon


@Composable
fun ExploreScreen(
    state: ExploreUiState,
    onMaterialToggle: (MaterialType) -> Unit,
    onClearFilter: () -> Unit,
    onRequestClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
    unreadMessages: Int,
    onMessages: () -> Unit
) {
    var origin by remember { mutableStateOf<Coordinates?>(null) }
    var radius by remember { mutableIntStateOf(0) }
    var flexibleOnly by remember { mutableStateOf(false) }
    val distances = remember(state.requests, origin) {
        state.requests.mapNotNull { r -> origin?.let { point ->
            r.coordinates?.let { r.id to point.distanceKm(it) }
        } }.toMap()
    }
    val visible = state.requests.filter {
        (!flexibleOnly || it.flexible) && (radius == 0 || (distances[it.id] ?: Double.MAX_VALUE) <= radius)
    }.sortedBy { distances[it.id] ?: Double.MAX_VALUE }
    Column(modifier = Modifier.fillMaxSize()) {
        AppTopBar(
            title = AppTexts.EXPLORE_REQUESTS,
            actions = {
                MessagesAction(unreadCount = unreadMessages, onClick = onMessages)
            }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Dimens.spaceMd, vertical = Dimens.spaceSm),
            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
        ) {
            MaterialChip(
                label = AppTexts.EXPLORE_ALL,
                selected = state.selectedMaterials.isEmpty(),
                onClick = onClearFilter
            )
            MaterialType.entries.forEach { type ->
                MaterialChip(
                    label = type.label,
                    selected = type in state.selectedMaterials,
                    onClick = { onMaterialToggle(type) },
                    icon = type.icon()
                )
            }
        }

        LocationButton { origin = it; if (radius == 0) radius = 5 }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
            MaterialChip(AppTexts.FLEXIBLE, flexibleOnly, { flexibleOnly = !flexibleOnly })
            if (origin != null) listOf(0, 2, 5, 10, 25).forEach { km ->
                MaterialChip(if (km == 0) AppTexts.ANY_DISTANCE else "$km km", radius == km, { radius = km })
            }
        }
        Text(
            text = pluralize(visible.size, AppTexts.AVAILABLE_ONE, AppTexts.AVAILABLE_MANY),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Dimens.spaceMd)
        )

        if (visible.isEmpty()) {
            EmptyState(
                message = AppTexts.EXPLORE_EMPTY,
                hint = AppTexts.EXPLORE_EMPTY_HINT
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).screenPadding(),
                verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
            ) {
                items(visible, key = { it.id }) { request ->
                    distances[request.id]?.let { Text("≈ %.1f km".format(it)) }
                    RequestCard(
                        request = request,
                        onClick = { onRequestClick(request.id) },
                        person = state.generators[request.generatorId],
                        onPersonClick = onUserClick
                    )
                }
            }
        }
    }
}