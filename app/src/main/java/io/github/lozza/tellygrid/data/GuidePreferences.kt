package io.github.lozza.tellygrid.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.app.Application
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import java.io.IOException

private val Context.guideDataStore by preferencesDataStore(name = "tellygrid_guide")

enum class GuideFilter(val label: String) {
    ALL("All channels"),
    FAVOURITES("Favourite channels"),
    FREEVIEW("Freeview"),
    // Persist the stable FAST enum name, but describe the currently curated
    // provider instead of exposing opaque implementation jargon.
    FAST("Pluto TV"),
    TIVIMATE("TiviMate"),
    ENTERTAINMENT("Entertainment"),
    MOVIES("Films"),
    SPORT("Sport"),
    KIDS("Kids"),
    NEWS("News"),
    DOCUMENTARY("Documentaries"),
}

enum class GuideDensity { COMFORTABLE, COMPACT }

/** A stable, account-free local reminder identity. */
data class GuideReminder(
    val channelId: String,
    val programmeId: String,
    val startsAtEpochMillis: Long,
    /** Display data is local-only, so a scheduled alert remains understandable offline. */
    val channelName: String = "",
    val programmeTitle: String = "",
) {
    companion object {
        fun forProgramme(channel: GuideChannel, programme: Programme) = GuideReminder(
            channelId = channel.id,
            programmeId = programme.id,
            startsAtEpochMillis = programme.startsAt.toEpochMilli(),
            channelName = channel.name,
            programmeTitle = programme.title,
        )
    }
}

data class GuideSettings(
    val favouriteChannelIds: Set<String> = emptySet(),
    val hiddenChannelIds: Set<String> = emptySet(),
    val channelOrder: List<String> = emptyList(),
    val filter: GuideFilter = GuideFilter.ALL,
    val providerFilter: ProviderId? = null,
    val disabledProviderIds: Set<ProviderId> = emptySet(),
    val density: GuideDensity = GuideDensity.COMFORTABLE,
    val providerSelections: Map<ProviderId, String> = emptyMap(),
    val launcherAppOrder: List<String> = emptyList(),
    /** Apps whose Watch Next entries are hidden from Home. New apps show by default. */
    val hiddenWatchNextPackages: Set<String> = emptySet(),
    val legacyMigrationComplete: Boolean = false,
    val reminders: Set<GuideReminder> = emptySet(),
    /** Shows saved to the Favourites tab, newest first. */
    val favouriteShows: List<FavouriteShow> = emptyList(),
    val region: TvRegion = TvRegion.ENGLAND_NI,
    /** Off by default: the Guide leaves out channels this TV has no way of opening. */
    val showAllChannels: Boolean = false,
    /** Unticked under "What you watch on", so left off Home and out of the Guide. Still on the Apps page. */
    val unusedPackages: Set<String> = emptySet(),
    /** False once someone has said they don't watch Freeview through an aerial. */
    val usesAerial: Boolean = true,
    /** Newest first. */
    val recentSearches: List<String> = emptyList(),
    val homeStyle: HomeStyle = HomeStyle.CHANNELS_SIDE_MENU,
)

/**
 * Where the viewer is in the Guide. Kept in memory and out of [GuideSettings], because it changes
 * on every arrow press and saving it each time redrew the whole app.
 */
class GuidePosition {
    var windowStartEpochMillis: Long? = null
    var channelId: String? = null
    var programmeId: String? = null
    /** The channel at the top of the screen, so coming back looks just as it was left. */
    var firstRow: Int? = null
}

/**
 * Device-local, account-free guide preferences. Provider credentials and playback
 * state intentionally never enter this store.
 */
class GuidePreferences(private val context: Context) {
    private object Keys {
        val favourites = stringSetPreferencesKey("favourite_channel_ids")
        val hidden = stringSetPreferencesKey("hidden_channel_ids")
        val order = stringPreferencesKey("channel_order")
        val filter = stringPreferencesKey("filter")
        val providerFilter = stringPreferencesKey("provider_filter")
        val disabledProviders = stringSetPreferencesKey("disabled_provider_ids")
        val selectedChannel = stringPreferencesKey("selected_channel_id")
        val selectedProgramme = stringPreferencesKey("selected_programme_id")
        val density = stringPreferencesKey("density")
        val legacyMigrationComplete = booleanPreferencesKey("legacy_preferences_migrated_v1")
        val reminders = stringSetPreferencesKey("programme_reminders_v1")
        val launcherAppOrder = stringPreferencesKey("launcher_app_order")
        val hiddenWatchNextPackages = stringSetPreferencesKey("hidden_watch_next_packages")
        val favouriteShows = stringSetPreferencesKey("favourite_shows_v1")
        val region = stringPreferencesKey("tv_region")
        val showAllChannels = booleanPreferencesKey("show_all_channels")
        val recentSearches = stringPreferencesKey("recent_searches")
        val unusedPackages = stringSetPreferencesKey("unused_packages")
        val usesAerial = booleanPreferencesKey("uses_aerial")
        val homeStyle = stringPreferencesKey("home_style")

        fun providerSelection(providerId: ProviderId) =
            stringPreferencesKey("provider_selection_${providerId.name.lowercase()}")
    }

    val settings: Flow<GuideSettings> = context.guideDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { values ->
            GuideSettings(
                favouriteChannelIds = values[Keys.favourites].orEmpty(),
                hiddenChannelIds = values[Keys.hidden].orEmpty(),
                channelOrder = values[Keys.order]?.split('|')?.filter(String::isNotBlank).orEmpty(),
                filter = values[Keys.filter].enumOrDefault(GuideFilter.ALL),
                providerFilter = values[Keys.providerFilter].providerOrNull(),
                disabledProviderIds = values[Keys.disabledProviders].orEmpty().mapNotNull {
                    runCatching { enumValueOf<ProviderId>(it) }.getOrNull()
                }.toSet(),
                density = values[Keys.density].enumOrDefault(GuideDensity.COMFORTABLE),
                providerSelections = ProviderId.values().mapNotNull { providerId ->
                    values[Keys.providerSelection(providerId)]?.let { providerId to it }
                }.toMap(),
                launcherAppOrder = values[Keys.launcherAppOrder]
                    ?.split('|')?.filter(String::isNotBlank).orEmpty(),
                hiddenWatchNextPackages = values[Keys.hiddenWatchNextPackages].orEmpty(),
                legacyMigrationComplete = values[Keys.legacyMigrationComplete] ?: false,
                reminders = values[Keys.reminders].orEmpty().mapNotNull(::decodeReminder).toSet(),
                favouriteShows = values[Keys.favouriteShows].orEmpty()
                    .mapNotNull(::decodeFavouriteShow)
                    .distinctBy { it.key }
                    .sortedByDescending { it.addedAtMillis },
                region = values[Keys.region].enumOrDefault(TvRegion.ENGLAND_NI),
                showAllChannels = values[Keys.showAllChannels] ?: false,
                unusedPackages = values[Keys.unusedPackages].orEmpty(),
                usesAerial = values[Keys.usesAerial] ?: true,
                recentSearches = values[Keys.recentSearches]?.lines()?.filter(String::isNotBlank).orEmpty(),
                homeStyle = values[Keys.homeStyle].enumOrDefault(HomeStyle.CHANNELS_SIDE_MENU),
            )
        }
        // Saving the place in the Guide changes nothing here, so it shouldn't redraw anything.
        .distinctUntilChanged()

    suspend fun savedSelection(): Pair<String?, String?> =
        context.guideDataStore.data.catch { emit(emptyPreferences()) }.first()
            .let { it[Keys.selectedChannel] to it[Keys.selectedProgramme] }

    /**
     * One-way, idempotent import of the pre-DataStore provider preference file. The
     * legacy file remains intact so a failed upgrade never erases a TV owner's app
     * choices.
     */
    suspend fun migrateLegacyPreferences() = context.guideDataStore.edit { values ->
        if (values[Keys.legacyMigrationComplete] == true) return@edit

        val legacyProviders = context.getSharedPreferences("provider_apps", Context.MODE_PRIVATE)
        val existingSelections = ProviderId.values().mapNotNull { providerId ->
            values[Keys.providerSelection(providerId)]?.let { providerId to it }
        }.toMap()
        val legacySelections = ProviderId.values().mapNotNull { providerId ->
            legacyProviders.getString(providerId.name, null)?.let { providerId to it }
        }.toMap()
        mergeProviderSelections(existingSelections, legacySelections).forEach { (providerId, packageName) ->
            val destination = Keys.providerSelection(providerId)
            values[destination] = packageName
        }

        values[Keys.legacyMigrationComplete] = true
    }

    suspend fun toggleFavourite(channelId: String) = context.guideDataStore.edit { values ->
        values[Keys.favourites] = values[Keys.favourites].orEmpty().toMutableSet().apply {
            if (!add(channelId)) remove(channelId)
        }
    }

    /** Adds the show to Favourites, or removes it if it is already there. */
    suspend fun toggleFavouriteShow(show: FavouriteShow) = context.guideDataStore.edit { values ->
        val saved = values[Keys.favouriteShows].orEmpty()
        val existing = saved.filter { decodeFavouriteShow(it)?.key == show.key }.toSet()
        values[Keys.favouriteShows] = if (existing.isNotEmpty()) {
            saved - existing
        } else {
            saved + encodeFavouriteShow(show.copy(addedAtMillis = System.currentTimeMillis()))
        }
    }

    suspend fun toggleHidden(channelId: String) = context.guideDataStore.edit { values ->
        values[Keys.hidden] = values[Keys.hidden].orEmpty().toMutableSet().apply {
            if (!add(channelId)) remove(channelId)
        }
    }

    suspend fun setFilter(filter: GuideFilter) = context.guideDataStore.edit { it[Keys.filter] = filter.name }

    suspend fun setProviderFilter(providerId: ProviderId?) = context.guideDataStore.edit { values ->
        if (providerId == null) values.remove(Keys.providerFilter) else values[Keys.providerFilter] = providerId.name
    }

    suspend fun toggleProviderEnabled(providerId: ProviderId) = context.guideDataStore.edit { values ->
        values[Keys.disabledProviders] = values[Keys.disabledProviders].orEmpty().toMutableSet().apply {
            if (!add(providerId.name)) remove(providerId.name)
        }
    }

    suspend fun clearFilters() = context.guideDataStore.edit { values ->
        values[Keys.filter] = GuideFilter.ALL.name
        values.remove(Keys.providerFilter)
    }

    suspend fun setSelection(channelId: String?, programmeId: String?) = context.guideDataStore.edit { values ->
        if (channelId == null) values.remove(Keys.selectedChannel) else values[Keys.selectedChannel] = channelId
        if (programmeId == null) values.remove(Keys.selectedProgramme) else values[Keys.selectedProgramme] = programmeId
    }

    suspend fun setShowAllChannels(show: Boolean) = context.guideDataStore.edit { it[Keys.showAllChannels] = show }

    suspend fun setAppUsed(packageName: String, used: Boolean) = context.guideDataStore.edit { values ->
        val unused = values[Keys.unusedPackages].orEmpty()
        values[Keys.unusedPackages] = if (used) unused - packageName else unused + packageName
    }

    suspend fun setHomeStyle(style: HomeStyle) = context.guideDataStore.edit { it[Keys.homeStyle] = style.name }

    suspend fun setUsesAerial(uses: Boolean) = context.guideDataStore.edit { it[Keys.usesAerial] = uses }

    suspend fun addRecentSearch(query: String) = context.guideDataStore.edit { values ->
        values[Keys.recentSearches] = withRecentSearch(values[Keys.recentSearches]?.lines().orEmpty(), query).joinToString("\n")
    }

    suspend fun clearRecentSearches() = context.guideDataStore.edit { it.remove(Keys.recentSearches) }

    /** Reminders whose programme has started have done their job. */
    suspend fun removePastReminders(nowMillis: Long) = context.guideDataStore.edit { values ->
        val saved = values[Keys.reminders] ?: return@edit
        values[Keys.reminders] = saved.filterTo(mutableSetOf()) { (decodeReminder(it)?.startsAtEpochMillis ?: 0) > nowMillis }
    }

    suspend fun setDensity(density: GuideDensity) = context.guideDataStore.edit { it[Keys.density] = density.name }

    /** Returns true when the record was added, false when it was cancelled. */
    suspend fun toggleReminder(reminder: GuideReminder): Boolean {
        var added = false
        context.guideDataStore.edit { values ->
            values[Keys.reminders] = values[Keys.reminders].orEmpty().toMutableSet().apply {
                val existing = firstOrNull { encoded ->
                    decodeReminder(encoded)?.sameProgramme(reminder) == true
                }
                added = existing == null
                if (existing == null) add(encodeReminder(reminder)) else remove(existing)
            }
        }
        return added
    }

    suspend fun selectProvider(providerId: ProviderId, packageName: String?) = context.guideDataStore.edit { values ->
        val key = Keys.providerSelection(providerId)
        if (packageName == null) values.remove(key) else values[key] = packageName
    }

    suspend fun setLauncherAppOrder(order: List<String>) = context.guideDataStore.edit {
        it[Keys.launcherAppOrder] = order.distinct().joinToString("|")
    }

    suspend fun toggleWatchNextApp(packageName: String) = context.guideDataStore.edit { values ->
        val hidden = values[Keys.hiddenWatchNextPackages].orEmpty()
        values[Keys.hiddenWatchNextPackages] =
            if (packageName in hidden) hidden - packageName else hidden + packageName
    }

    suspend fun setOrder(order: List<String>) = context.guideDataStore.edit {
        it[Keys.order] = order.distinct().joinToString("|")
    }

    suspend fun restoreHiddenChannels() = context.guideDataStore.edit { it.remove(Keys.hidden) }

    suspend fun setRegion(region: TvRegion) = context.guideDataStore.edit { it[Keys.region] = region.name }
}

class GuideViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = GuidePreferences(application)
    private val reminderScheduler = io.github.lozza.tellygrid.playback.ReminderScheduler(application)
    /** Starts at now each time TellyGrid does, on the channel from last time. */
    val position = GuidePosition()
    private var saveSelection: Job? = null
    val settings = preferences.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GuideSettings(),
    )

    init {
        viewModelScope.launch {
            preferences.migrateLegacyPreferences()
            preferences.removePastReminders(System.currentTimeMillis())
        }
        viewModelScope.launch {
            val (channelId, programmeId) = preferences.savedSelection()
            if (position.channelId == null) {
                position.channelId = channelId
                position.programmeId = programmeId
            }
        }
    }

    fun toggleFavourite(channelId: String) = viewModelScope.launch { preferences.toggleFavourite(channelId) }
    fun toggleFavouriteShow(show: FavouriteShow) = viewModelScope.launch { preferences.toggleFavouriteShow(show) }
    fun toggleHidden(channelId: String) = viewModelScope.launch { preferences.toggleHidden(channelId) }
    fun setFilter(filter: GuideFilter) = viewModelScope.launch { preferences.setFilter(filter) }
    fun setProviderFilter(providerId: ProviderId?) = viewModelScope.launch {
        preferences.setProviderFilter(providerId)
    }
    fun toggleProviderEnabled(providerId: ProviderId) = viewModelScope.launch {
        preferences.toggleProviderEnabled(providerId)
    }
    fun clearFilters() = viewModelScope.launch { preferences.clearFilters() }
    fun moveTo(channelId: String?, programmeId: String?, windowStartEpochMillis: Long) {
        position.channelId = channelId
        position.programmeId = programmeId
        position.windowStartEpochMillis = windowStartEpochMillis
        // Written every so often, not on every press.
        if (saveSelection?.isActive == true) return
        saveSelection = viewModelScope.launch {
            delay(5_000)
            preferences.setSelection(position.channelId, position.programmeId)
        }
    }
    fun openSearchResult(channelId: String, programmeId: String, timelineStart: Long) {
        moveTo(channelId, programmeId, timelineStart)
        clearFilters()
    }
    fun setShowAllChannels(show: Boolean) = viewModelScope.launch { preferences.setShowAllChannels(show) }
    fun setAppUsed(packageName: String, used: Boolean) = viewModelScope.launch { preferences.setAppUsed(packageName, used) }
    fun setHomeStyle(style: HomeStyle) = viewModelScope.launch { preferences.setHomeStyle(style) }
    fun setUsesAerial(uses: Boolean) = viewModelScope.launch { preferences.setUsesAerial(uses) }
    fun addRecentSearch(query: String) = viewModelScope.launch { preferences.addRecentSearch(query) }
    fun clearRecentSearches() = viewModelScope.launch { preferences.clearRecentSearches() }
    fun setDensity(density: GuideDensity) = viewModelScope.launch { preferences.setDensity(density) }
    fun toggleReminder(reminder: GuideReminder, notificationsAllowed: Boolean) = viewModelScope.launch {
        if (preferences.toggleReminder(reminder)) {
            reminderScheduler.schedule(reminder, notificationsAllowed)
        } else {
            reminderScheduler.cancel(reminder)
        }
    }
    fun reconcileReminders(notificationsAllowed: Boolean) = viewModelScope.launch {
        reminderScheduler.reconcile(settings.value.reminders, notificationsAllowed)
    }
    fun setOrder(order: List<String>) = viewModelScope.launch { preferences.setOrder(order) }
    fun selectProvider(providerId: ProviderId, packageName: String?) = viewModelScope.launch {
        preferences.selectProvider(providerId, packageName)
    }
    fun setLauncherAppOrder(order: List<String>) = viewModelScope.launch {
        preferences.setLauncherAppOrder(order)
    }
    fun toggleWatchNextApp(packageName: String) = viewModelScope.launch {
        preferences.toggleWatchNextApp(packageName)
    }
    fun restoreHiddenChannels() = viewModelScope.launch { preferences.restoreHiddenChannels() }
    fun setRegion(region: TvRegion) = viewModelScope.launch { preferences.setRegion(region) }
}

internal fun withRecentSearch(saved: List<String>, query: String): List<String> {
    val clean = query.trim().replace('\n', ' ')
    if (clean.isEmpty()) return saved
    return (listOf(clean) + saved.filterNot { it.equals(clean, ignoreCase = true) || it.isBlank() }).take(8)
}

private inline fun <reified T : Enum<T>> String?.enumOrDefault(default: T): T =
    runCatching { enumValueOf<T>(this.orEmpty()) }.getOrDefault(default)

private fun String?.providerOrNull(): ProviderId? =
    runCatching { enumValueOf<ProviderId>(this.orEmpty()) }.getOrNull()

/** Existing DataStore choices always win over values imported from legacy storage. */
internal fun mergeProviderSelections(
    existing: Map<ProviderId, String>,
    legacy: Map<ProviderId, String>,
): Map<ProviderId, String> = legacy + existing

internal fun encodeReminder(reminder: GuideReminder): String = listOf(
    reminder.channelId,
    reminder.programmeId,
    reminder.startsAtEpochMillis.toString(),
    reminder.channelName,
    reminder.programmeTitle,
).joinToString("\t") { java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(it.toByteArray()) }

internal fun decodeReminder(value: String): GuideReminder? {
    val parts = value.split('\t')
    if (parts.size == 3) {
        // Read records saved by alpha.6; the next interaction upgrades them safely.
        val start = parts.getOrNull(2)?.toLongOrNull() ?: return null
        val channelId = parts.getOrNull(0)?.takeIf(String::isNotBlank) ?: return null
        val programmeId = parts.getOrNull(1)?.takeIf(String::isNotBlank) ?: return null
        return GuideReminder(channelId, programmeId, start)
    }
    if (parts.size != 5) return null
    val decoded = runCatching {
        parts.map { String(java.util.Base64.getUrlDecoder().decode(it)) }
    }.getOrNull() ?: return null
    val start = decoded[2].toLongOrNull() ?: return null
    val channelId = decoded[0].takeIf(String::isNotBlank) ?: return null
    val programmeId = decoded[1].takeIf(String::isNotBlank) ?: return null
    return GuideReminder(channelId, programmeId, start, decoded[3], decoded[4])
}

/** Metadata may be refreshed, but a reminder always identifies one programme slot. */
internal fun GuideReminder.sameProgramme(other: GuideReminder): Boolean =
    channelId == other.channelId &&
        programmeId == other.programmeId &&
        startsAtEpochMillis == other.startsAtEpochMillis

fun List<GuideChannel>.forGuideSettings(settings: GuideSettings): List<GuideChannel> {
    val visible = filterNot { channel ->
        channel.id in settings.hiddenChannelIds ||
            ((channel.playback as? PlaybackTarget.ProviderHandoff)?.provider?.id?.let {
                it in settings.disabledProviderIds
            } == true)
    }
    val categoryFiltered = visible.filter { channel ->
        when (settings.filter) {
            GuideFilter.ALL -> true
            GuideFilter.FAVOURITES -> channel.id in settings.favouriteChannelIds
            GuideFilter.FREEVIEW -> (channel.playback as? PlaybackTarget.ProviderHandoff)?.terrestrialLcn != null
            // "PLUTO TV" is a provider view, not a genre. Pluto movie, sport
            // and kids rows must still participate in the matching genre view.
            GuideFilter.FAST ->
                (channel.playback as? PlaybackTarget.ProviderHandoff)?.provider?.id == ProviderId.PLUTO_TV
            GuideFilter.TIVIMATE -> channel.playback is PlaybackTarget.PublishedChannel
            GuideFilter.ENTERTAINMENT -> channel.category == GuideCategory.ENTERTAINMENT
            GuideFilter.MOVIES -> channel.category == GuideCategory.MOVIES
            GuideFilter.SPORT -> channel.category == GuideCategory.SPORT
            GuideFilter.KIDS -> channel.category == GuideCategory.KIDS
            GuideFilter.NEWS -> channel.category == GuideCategory.NEWS
            GuideFilter.DOCUMENTARY -> channel.category == GuideCategory.DOCUMENTARY
        }
    }
    val filtered = settings.providerFilter?.let { selectedProvider ->
        categoryFiltered.filter {
            val playback = it.playback as? PlaybackTarget.ProviderHandoff
            // Freeview is everything the aerial gets, whoever else shows it.
            if (selectedProvider == ProviderId.FREEVIEW) playback?.terrestrialLcn != null else playback?.provider?.id == selectedProvider
        }
    } ?: categoryFiltered
    if (settings.channelOrder.isEmpty()) return filtered
    val orderIndex = settings.channelOrder.withIndex().associate { it.value to it.index }
    return filtered.sortedWith(compareBy<GuideChannel> { orderIndex[it.id] ?: Int.MAX_VALUE }.thenBy { it.number })
}
