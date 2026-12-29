package io.github.kashish1809.geoimage.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.SavedPlace
import io.github.kashish1809.geoimage.location.FoundPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Finds places by name. It asks only when told to, never while someone is still typing. */
@Stable
class PlaceSearch(
    private val scope: CoroutineScope,
    private val find: suspend (String) -> List<FoundPlace>?,
) {
    sealed interface State {
        data object Idle : State
        data object Searching : State
        /** Nobody could be asked, usually because there is no internet. */
        data object Unreachable : State
        data class Found(val words: String, val places: List<FoundPlace>) : State
    }

    var state by mutableStateOf<State>(State.Idle)
        private set
    private var job: Job? = null

    fun start(words: String) {
        val asked = words.trim()
        if (asked.isEmpty()) return
        job?.cancel()
        state = State.Searching
        job = scope.launch {
            val places = find(asked)
            state = if (places == null) State.Unreachable else State.Found(asked, places)
        }
    }

    fun clear() {
        job?.cancel()
        state = State.Idle
    }
}

@Composable
fun rememberPlaceSearch(vm: MainViewModel): PlaceSearch {
    val scope = rememberCoroutineScope()
    return remember(vm) { PlaceSearch(scope, vm::searchPlaces) }
}

/** What a search found, with matching [saved] addresses and a way to use the map instead. */
@Composable
fun SearchResults(
    search: PlaceSearch,
    saved: List<SavedPlace> = emptyList(),
    onPickSaved: (SavedPlace) -> Unit = {},
    onUsePin: (() -> Unit)? = null,
    onPick: (FoundPlace) -> Unit,
) {
    val state = search.state
    if (state == PlaceSearch.State.Idle) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (state) {
            PlaceSearch.State.Searching -> ResultCard {
                Text("Searching…", Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            PlaceSearch.State.Unreachable -> ResultCard {
                SettingRow("The search can't be reached", subtitle = "Check your internet connection and try again.")
            }
            is PlaceSearch.State.Found -> {
                if (state.places.isEmpty()) {
                    ResultCard { SettingRow("Nothing found for \"${state.words}\"", subtitle = "Try adding the city or the state.") }
                } else {
                    ResultHeading("Places found")
                    ResultCard {
                        state.places.forEach { place ->
                            SettingRow(
                                place.name,
                                Icons.Outlined.Place,
                                // The name is the first part of the address, so it isn't said twice.
                                subtitle = place.address.fullAddress.substringAfter(',', "").trim(),
                                onClick = { onPick(place) },
                            )
                        }
                    }
                }
                val mine = saved.filter { it.matches(state.words) }
                if (mine.isNotEmpty()) {
                    ResultHeading("In my addresses")
                    ResultCard {
                        mine.forEach { place ->
                            SettingRow(
                                place.name,
                                Icons.Outlined.BookmarkBorder,
                                subtitle = place.title.ifBlank { place.address },
                                onClick = { onPickSaved(place) },
                            )
                        }
                    }
                }
            }
            PlaceSearch.State.Idle -> Unit
        }
        if (onUsePin != null && state != PlaceSearch.State.Searching) {
            ResultCard {
                NavRow("Not in the list?", Icons.Outlined.Place, subtitle = "Put a pin on the map instead", onClick = onUsePin)
            }
        }
    }
}

@Composable
private fun ResultHeading(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 12.dp, top = 8.dp))
}

@Composable
private fun ResultCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) { Column(content = content) }
}
