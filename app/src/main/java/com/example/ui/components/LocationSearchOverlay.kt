package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.PlaceLocation
import com.example.data.model.SearchFieldTarget
import com.example.ui.state.LocalizedCopy

@Composable
fun LocationSearchOverlay(
  target: SearchFieldTarget,
  query: String,
  results: List<PlaceLocation>,
  isSearching: Boolean,
  language: AppLanguage,
  copy: LocalizedCopy,
  onQueryChanged: (String) -> Unit,
  onSelectPlace: (PlaceLocation) -> Unit,
  onUseCurrentGps: () -> Unit,
  onPickOnMap: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  savedPlaces: List<PlaceLocation> = emptyList(),
  onSelectSavedPlace: (PlaceLocation) -> Unit = onSelectPlace,
  onToggleSavePlace: ((PlaceLocation) -> Unit)? = null,
  onRemoveSavedPlace: ((String) -> Unit)? = null,
  onRetrySearch: (() -> Unit)? = null,
  onUseTypedPlace: ((String) -> Unit)? = null,
) {
  BackHandler(onBack = onClose)

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier =
      modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding()
        .testTag("location_search_overlay"),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Header + Search input
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(
              onClick = onClose,
              modifier = Modifier.testTag("close_search_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_close_search),
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            Text(
              text =
                when (target) {
                  SearchFieldTarget.PICKUP -> copy.searchPickupTitle
                  SearchFieldTarget.DROP -> copy.searchDropTitle
                  SearchFieldTarget.VIA_STOP -> copy.searchStopTitle
                },
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          OutlinedTextField(
            value = query,
            onValueChange = onQueryChanged,
            singleLine = true,
            placeholder = { Text(copy.searchInputPlaceholder) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.cd_search_location),
                tint =
                  when (target) {
                    SearchFieldTarget.PICKUP -> MaterialTheme.colorScheme.primary
                    SearchFieldTarget.DROP -> MaterialTheme.colorScheme.secondary
                    SearchFieldTarget.VIA_STOP -> MaterialTheme.colorScheme.tertiary
                  },
              )
            },
            trailingIcon = {
              if (query.isNotEmpty()) {
                IconButton(
                  onClick = { onQueryChanged("") },
                  modifier = Modifier.testTag("clear_search_query_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Clear,
                    contentDescription = stringResource(R.string.cd_clear_filters),
                  )
                }
              }
            },
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.background,
                unfocusedContainerColor = MaterialTheme.colorScheme.background,
              ),
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("location_search_input"),
          )

          if (isSearching) {
            LinearProgressIndicator(
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      // Quick shortcuts + Photon Autocomplete list
      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("location_search_results_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        item(key = "gps_shortcut") {
          Card(
            shape = RoundedCornerShape(16.dp),
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
              ),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClick = onUseCurrentGps)
                .testTag("use_current_gps_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.MyLocation,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = copy.useCurrentGpsLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }

        item(key = "pick_on_map_shortcut") {
          OutlinedButton(
            onClick = onPickOnMap,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("search_sheet_pick_on_map_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AddLocationAlt,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = copy.pickOnMapButton,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
        }

        if (query.isBlank() && savedPlaces.isNotEmpty()) {
          item(key = "saved_places_header") {
            Text(
              text = copy.savedPlacesTitle,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(top = 8.dp, bottom = 4.dp).testTag("saved_places_header_title"),
            )
          }
          items(savedPlaces, key = { "saved_${it.id}" }) { place ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectSavedPlace(place) }
                .testTag("saved_place_item_${place.id}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Star,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = place.displayName(language),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = place.formattedSubtitle(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (onRemoveSavedPlace != null) {
                  IconButton(
                    onClick = { onRemoveSavedPlace(place.id) },
                    modifier = Modifier.testTag("remove_saved_place_${place.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = stringResource(R.string.cd_clear_filters),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }

        item(key = "results_section_header") {
          Text(
            text =
              if (isSearching) copy.searchingPlacesLabel
              else if (query.trim().length < 2) copy.popularNearbyHeader
              else "India (${results.size})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
          )
        }

        if (results.isEmpty() && !isSearching) {
          item(key = "empty_search_results") {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.SearchOff,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(40.dp),
                )
                Text(
                  text = copy.noPlacesFoundLabel,
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val cleanTyped = query.trim()
                if (cleanTyped.length >= 2) {
                  if (onRetrySearch != null) {
                    OutlinedButton(
                      onClick = onRetrySearch,
                      shape = RoundedCornerShape(14.dp),
                      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("retry_search_button"),
                    ) {
                      Text(text = copy.retrySearchButton, fontWeight = FontWeight.Bold)
                    }
                  }
                  if (onUseTypedPlace != null) {
                    OutlinedButton(
                      onClick = { onUseTypedPlace(cleanTyped) },
                      shape = RoundedCornerShape(14.dp),
                      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("use_typed_place_button"),
                    ) {
                      Text(
                        text = "${copy.useTypedPlacePrefix} \"$cleanTyped\"",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                  OutlinedButton(
                    onClick = onPickOnMap,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("empty_results_pick_on_map_button"),
                  ) {
                    Text(text = copy.pickOnMapButton, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        } else {
          items(items = results, key = { "${it.id}_${it.latitude}_${it.longitude}" }) { place ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .heightIn(min = 56.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .clickable(role = Role.Button, onClick = { onSelectPlace(place) })
                  .testTag("search_result_${place.id}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.LocationOn,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(24.dp),
                )
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = place.displayName(language),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = place.formattedSubtitle(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (onToggleSavePlace != null) {
                  val isSaved =
                    savedPlaces.any {
                      it.id == place.id || it.name.equals(place.name, ignoreCase = true)
                    }
                  IconButton(
                    onClick = { onToggleSavePlace(place) },
                    modifier = Modifier.testTag("save_place_button_${place.id}"),
                  ) {
                    Icon(
                      imageVector = if (isSaved) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                      contentDescription = copy.saveAsFavoriteButton,
                      tint =
                        if (isSaved) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
  }
}
