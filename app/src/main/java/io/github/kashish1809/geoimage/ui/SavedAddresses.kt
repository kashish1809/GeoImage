package io.github.kashish1809.geoimage.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.SavedPlace
import io.github.kashish1809.geoimage.ui.theme.Muted

/** Settings, My addresses: every saved address, with edit and delete. */
@Composable
fun SavedAddresses(vm: MainViewModel, places: List<SavedPlace>, onEdit: (SavedPlace) -> Unit) {
    var deleting by remember { mutableStateOf<SavedPlace?>(null) }
    if (places.isEmpty()) {
        Text(
            "No saved addresses yet. Tap + to add one, or tap Save to my addresses on the Address page.",
            color = Muted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
        )
        return
    }
    places.forEach { place ->
        key(place.id) {
            var menu by remember { mutableStateOf(false) }
            Spacer(Modifier.height(10.dp))
            SavedPlaceCard(vm, place, onClick = { onEdit(place) }) {
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More for ${place.name}")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit or rename") }, onClick = {
                            menu = false
                            onEdit(place)
                        })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = {
                            menu = false
                            deleting = place
                        })
                    }
                }
            }
        }
    }
    Text(
        "Load these from the Address button on the camera, or when you add an address to a photo. Small maps © OpenStreetMap contributors.",
        style = MaterialTheme.typography.bodySmall,
        color = Muted,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
    )
    deleting?.let { place ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${place.name}?") },
            text = { Text("It is only taken off this list. Photos that already use it stay as they are.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deletePlace(place.id)
                    deleting = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

/** Adds a saved address, or changes [place]. */
@Composable
fun SavedAddressPage(vm: MainViewModel, place: SavedPlace?, onDone: () -> Unit) {
    val form = remember { if (place != null) AddressForm.of(place) else AddressForm() }
    var name by remember { mutableStateOf(place?.name.orEmpty()) }
    val taken = vm.settings.value.savedPlaces.any { it.id != place?.id && it.name.equals(name.trim(), ignoreCase = true) }
    AddressPage(
        vm = vm,
        form = form,
        title = if (place != null) "Edit address" else "New address",
        saveLabel = "Save",
        canSave = name.isNotBlank() && !taken && form.usable && !form.looking,
        onClose = onDone,
        onSave = {
            vm.savePlace(form.toSaved(place?.id ?: 0L, name))
            onDone()
        },
        offerSaved = false,
        hint = "Without latitude and longitude, only the words are saved.".takeIf { !form.hasPosition },
        top = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(SavedPlace.MAX_NAME) },
                label = { Text("Name") },
                placeholder = { Text("Such as Head office") },
                singleLine = true,
                isError = taken,
                supportingText = if (taken) ({ Text("You already have an address with this name.") }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}
