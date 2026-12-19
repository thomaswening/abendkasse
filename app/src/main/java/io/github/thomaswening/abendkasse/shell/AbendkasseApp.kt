package io.github.thomaswening.abendkasse.shell

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.profile.Profile
import io.github.thomaswening.abendkasse.profile.ProfileStore
import io.github.thomaswening.abendkasse.settings.SettingsDraft
import io.github.thomaswening.abendkasse.settings.SettingsScreen
import io.github.thomaswening.abendkasse.setup.SetupScreen
import io.github.thomaswening.abendkasse.setup.SetupState
import io.github.thomaswening.abendkasse.start.StartScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** What the store holds: nothing read yet, no profile (first start), or the profile. */
private sealed interface StoredProfile {
    data object Loading : StoredProfile
    data object Missing : StoredProfile
    data class Present(val profile: Profile) : StoredProfile
}

/** Which screen is shown once a profile exists. */
private sealed interface Destination {
    data object Start : Destination

    /** The settings, with the changes not yet saved. */
    data class Settings(val draft: SettingsDraft) : Destination

    /** The profile's details, opened from the settings, which keep their unsaved [settings]. */
    data class EditProfile(val settings: Settings) : Destination
}

/**
 * The app's screens. On first start, while [store] has no profile, the setup is shown; once it has saved one,
 * the start screen ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)).
 * The setup and the settings export, import and delete [storedData].
 */
@Composable
internal fun AbendkasseApp(store: ProfileStore, storedData: StoredData, modifier: Modifier = Modifier) {
    val storedProfiles = remember(store) {
        store.profile.map { profile -> profile?.let(StoredProfile::Present) ?: StoredProfile.Missing }
    }
    val storedProfile by storedProfiles.collectAsState(initial = StoredProfile.Loading)
    // Lives as long as the app's window, so that an import or a deletion that changes the screen still finishes.
    val scope = rememberCoroutineScope()
    // One for all screens, so that the message after deleting all data still shows on the setup.
    val snackbarHostState = remember { SnackbarHostState() }
    when (val stored = storedProfile) {
        StoredProfile.Loading -> Unit
        StoredProfile.Missing -> DataTransfer(storedData, snackbarHostState, scope) { dataActions ->
            SetupScreen(
                onDone = { performer -> scope.launch { store.save(Profile.withDefaults(performer)) } },
                modifier = modifier,
                onImport = dataActions.onImport,
                snackbarHostState = snackbarHostState,
            )
        }
        is StoredProfile.Present -> ProfileScreens(
            profile = stored.profile,
            onSave = { profile -> scope.launch { store.save(profile) } },
            transfer = Transfer(storedData, snackbarHostState, scope),
            modifier = modifier,
        )
    }
}

/** What the settings need to export, import and delete the stored data. */
private class Transfer(val storedData: StoredData, val snackbarHostState: SnackbarHostState, val scope: CoroutineScope)

/** The screens once [profile] exists. [onSave] stores a changed profile. */
@Composable
private fun ProfileScreens(profile: Profile, onSave: (Profile) -> Unit, transfer: Transfer, modifier: Modifier = Modifier) {
    var destination by remember { mutableStateOf<Destination>(Destination.Start) }
    when (val shown = destination) {
        Destination.Start -> StartScreen(
            // The invoice form comes in Phase 3 (docs/roadmap.md). Until then the button does nothing.
            onNewInvoice = {},
            onOpenSettings = { destination = Destination.Settings(SettingsDraft.of(profile)) },
            modifier = modifier,
            snackbarHostState = transfer.snackbarHostState,
        )
        is Destination.Settings -> DataTransfer(
            storedData = transfer.storedData,
            snackbarHostState = transfer.snackbarHostState,
            scope = transfer.scope,
            onImported = { destination = Destination.Start },
        ) { dataActions ->
            SettingsScreen(
                draft = shown.draft,
                performer = profile.performer,
                onChange = { draft -> destination = Destination.Settings(draft) },
                onSave = {
                    onSave(shown.draft.appliedTo(profile))
                    destination = Destination.Start
                },
                onEditProfile = { destination = Destination.EditProfile(shown) },
                onBack = { destination = Destination.Start },
                modifier = modifier,
                hasUnsavedChanges = shown.draft != SettingsDraft.of(profile),
                dataActions = dataActions,
                snackbarHostState = transfer.snackbarHostState,
            )
        }
        is Destination.EditProfile -> {
            BackHandler { destination = shown.settings }
            SetupScreen(
                onDone = { performer ->
                    onSave(profile.copy(performer = performer))
                    destination = shown.settings
                },
                initialState = SetupState.editing(profile.performer),
                doneLabel = R.string.setup_save,
                modifier = modifier,
            )
        }
    }
}
