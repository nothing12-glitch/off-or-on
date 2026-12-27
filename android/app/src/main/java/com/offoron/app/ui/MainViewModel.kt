package com.offoron.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.offoron.app.OffOrOnApp
import com.offoron.app.data.QueueKey
import com.offoron.app.data.model.DaySchedule
import com.offoron.app.data.model.LiveStatus
import com.offoron.app.data.model.PowerState
import com.offoron.app.data.model.ScheduleSnapshot
import com.offoron.app.data.model.UserLocation
import com.offoron.app.notif.OutageNotifier
import com.offoron.app.widget.StatusWidgetReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeUiState(
    val locations: List<UserLocation> = emptyList(),
    val selected: UserLocation? = null,
    val snapshot: ScheduleSnapshot? = null,
    val status: LiveStatus? = null,
    val groupMap: Map<String, PowerState> = emptyMap(),
    val regionQueues: List<String> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val showOnboarding: Boolean = false,
    val alertsEnabled: Boolean = true,
)

class MainViewModel(private val app: OffOrOnApp) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState(loading = true))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    val locations: StateFlow<List<UserLocation>> = app.locationStore.locations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Bumped whenever the selection changes or a manual refresh starts, so a
    // slow response for an old location can never paint over the new one.
    private var refreshGen = 0
    private var queuesGen = 0

    init {
        _state.value = _state.value.copy(alertsEnabled = app.alertsEnabled())
        viewModelScope.launch {
            combine(app.locationStore.locations, app.locationStore.selectedId) { list, selectedId ->
                list to (list.firstOrNull { it.id == selectedId } ?: list.firstOrNull())
            }.collect { (list, selected) ->
                val previous = _state.value.selected
                val switched = selected?.id != previous?.id
                if (switched) {
                    refreshGen++
                    _state.value = _state.value.copy(
                        locations = list,
                        selected = selected,
                        snapshot = null,
                        status = null,
                        groupMap = emptyMap(),
                        regionQueues = emptyList(),
                        error = null,
                        loading = selected != null,
                    )
                } else {
                    _state.value = _state.value.copy(locations = list, selected = selected)
                }
                if (!app.onboardingDone() && list.isNotEmpty()) app.setOnboardingDone(true)
                _state.value = _state.value.copy(showOnboarding = !app.onboardingDone() && list.isEmpty())
                if (selected != null) {
                    loadQueues(selected.region)
                    refresh(force = false)
                } else {
                    _state.value = _state.value.copy(loading = false)
                }
            }
        }
    }

    fun loadMap(region: String = "kyiv-city") {
        val gen = refreshGen
        viewModelScope.launch {
            app.repository.groupMap(region).getOrNull()?.let { map ->
                if (gen == refreshGen && map.isNotEmpty()) {
                    _state.value = _state.value.copy(groupMap = map)
                }
            }
        }
    }

    fun loadQueues(region: String) {
        val gen = ++queuesGen
        viewModelScope.launch {
            val snapshot = app.repository.schedule(region).getOrNull() ?: return@launch
            if (gen == queuesGen) {
                _state.value = _state.value.copy(
                    regionQueues = snapshot.days.map { it.group }.distinct().sortedWith(QueueKey.comparator),
                )
            }
        }
    }

    fun refresh(force: Boolean) {
        val selected = _state.value.selected ?: return
        val gen = ++refreshGen
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            val scheduleResult = app.repository.schedule(selected.region, forceRefresh = force)
            val mapResult = app.repository.groupMap(selected.region)
            if (gen != refreshGen || _state.value.selected?.id != selected.id) return@launch
            val snapshot = scheduleResult.getOrNull()
            snapshot?.let { withContext(Dispatchers.IO) { app.historyStore.record(it) } }
            val freshMap = mapResult.getOrNull().orEmpty()
            val groupMap = if (freshMap.isNotEmpty()) freshMap else _state.value.groupMap
            val group = selected.group
            val newStatus = if (group != null && groupMap.isNotEmpty()) {
                val state = groupMap[group] ?: PowerState.UNKNOWN
                LiveStatus(
                    state = state,
                    checkedAtEpochMs = System.currentTimeMillis(),
                    description = if (state == PowerState.OFF) "За графіком outage-data-ua" else null,
                )
            } else null
            newStatus?.let { s ->
                val prev = app.lastAlertState(selected.id)
                if (app.alertsEnabled() && selected.notify && prev != null && prev != "UNKNOWN" &&
                    s.state.name != "UNKNOWN" && prev != s.state.name
                ) {
                    when (s.state) {
                        PowerState.OFF ->
                            OutageNotifier.postNow(app, "Ой, лишенько! 🕯️",
                                "${selected.name} · група ${selected.group ?: "?"}", OutageNotifier.CHANNEL_OFF)
                        PowerState.ON ->
                            OutageNotifier.postNow(app, "Ура, хай буде світло! 💡",
                                "${selected.name} · усе гаразд", OutageNotifier.CHANNEL_ON)
                        else -> Unit
                    }
                }
                app.setLastAlertState(selected.id, s.state.name)
            }
            _state.value = _state.value.copy(
                snapshot = snapshot ?: _state.value.snapshot,
                status = newStatus ?: _state.value.status,
                groupMap = groupMap,
                loading = false,
                error = if (scheduleResult.isFailure && mapResult.isFailure) {
                    "Не вдалося оновити дані. Показано кеш."
                } else null,
            )
            snapshot?.let {
                withContext(Dispatchers.IO) {
                    OutageNotifier.rescheduleFor(app, selected, it.days, app.leadMinutes())
                }
            }
            StatusWidgetReceiver.refreshWidgets(app)
        }
    }

    fun addLocation(name: String, group: String?, region: String = "kyiv-city") {
        viewModelScope.launch {
            val id = System.currentTimeMillis().toString()
            app.locationStore.upsert(
                UserLocation(
                    id = id,
                    name = name,
                    region = region,
                    group = group,
                )
            )
            app.locationStore.select(id)
        }
    }

    fun leadMinutes(): Int = app.leadMinutes()

    /** Location, whether it has light now (null if unknown) and a short description. */
    suspend fun statusLines(locations: List<UserLocation>): List<Triple<UserLocation, Boolean?, String>> {
        val kyiv = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Kyiv"))
        val today = kyiv.toLocalDate().toString()
        val now = kyiv.hour * 60 + kyiv.minute
        return locations.map { loc ->
            val day = app.repository.schedule(loc.region, forceRefresh = false).getOrNull()
                ?.days?.firstOrNull { it.dateIso == today && it.group == loc.group }
                ?: return@map Triple(loc, null as Boolean?, "немає графіка")
            val off = day.slots.mapNotNull {
                val s = minutesOf(it.startIso) ?: return@mapNotNull null
                val e = minutesOf(it.endIso) ?: return@mapNotNull null
                s to if (e <= s) e + 24 * 60 else e
            }
            val current = off.firstOrNull { now >= it.first && now < it.second }
            val to = current?.second ?: off.map { it.first }.filter { it > now }.minOrNull() ?: 24 * 60
            val time = "%02d:%02d".format((to / 60) % 24, to % 60)
            Triple(loc, (current == null) as Boolean?, if (current == null) "є до $time" else "немає до $time")
        }
    }

    fun setLocationNotify(location: UserLocation, enabled: Boolean) {
        viewModelScope.launch {
            val updated = location.copy(notify = enabled)
            app.locationStore.upsert(updated)
            app.setLastAlertState(location.id, null)
            val snapshot = app.repository.schedule(location.region, forceRefresh = false).getOrNull()
            withContext(Dispatchers.IO) {
                if (!enabled) OutageNotifier.cancelFor(app, location.id)
                else snapshot?.let { OutageNotifier.rescheduleFor(app, updated, it.days, app.leadMinutes()) }
            }
        }
    }

    fun removeLocation(id: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { OutageNotifier.cancelFor(app, id) }
            app.setLastAlertState(id, null)
            app.locationStore.remove(id)
        }
    }

    fun updateLocation(id: String, name: String, group: String?, region: String) {
        viewModelScope.launch {
            val existing = app.locationStore.locations.first().firstOrNull { it.id == id }
                ?: return@launch
            app.locationStore.upsert(existing.copy(name = name, region = region, group = group))
            app.setLastAlertState(id, null)
            if (_state.value.selected?.id == id) {
                if (region != existing.region) {
                    _state.value = _state.value.copy(snapshot = null, status = null, groupMap = emptyMap())
                    loadQueues(region)
                }
                refresh(force = true)
            }
        }
    }

    fun setLeadMinutes(minutes: Int) {
        app.setLeadMinutes(minutes)
        val selected = _state.value.selected ?: return
        _state.value.snapshot?.let {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    OutageNotifier.rescheduleFor(app, selected, it.days, minutes)
                }
            }
        }
    }

    fun setAlerts(enabled: Boolean) {
        app.setAlertsEnabled(enabled)
        _state.value = _state.value.copy(alertsEnabled = enabled)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (enabled) {
                    _state.value.snapshot?.let { snap ->
                        _state.value.selected?.let { OutageNotifier.rescheduleFor(app, it, snap.days, app.leadMinutes()) }
                    }
                } else {
                    OutageNotifier.cancelAll(app)
                }
            }
        }
    }

    fun finishOnboarding(name: String, region: String, group: String?) {
        app.setOnboardingDone(true)
        _state.value = _state.value.copy(showOnboarding = false)
        addLocation(name.ifBlank { "Дім" }, group, region)
    }

    fun skipOnboarding() {
        app.setOnboardingDone(true)
        _state.value = _state.value.copy(showOnboarding = false)
    }

    fun selectLocation(id: String) {
        viewModelScope.launch { app.locationStore.select(id) }
    }

    fun statsForSelected(days: Int): List<com.offoron.app.data.DayStats> {
        val sel = _state.value.selected ?: return emptyList()
        val group = sel.group ?: return emptyList()
        return app.historyStore.statsForGroup(sel.region, group, days)
    }

    fun summaryForSelected(days: Int): Pair<Int, Int> {
        val sel = _state.value.selected ?: return 0 to 0
        val group = sel.group ?: return 0 to 0
        return app.historyStore.summary(sel.region, group, days)
    }

    /** Time left until the next switch today as "h:mm", or null when nothing more is planned. */
    fun countdown(): String? {
        val selected = _state.value.selected ?: return null
        val group = selected.group ?: return null
        val kyiv = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Kyiv"))
        val today = kyiv.toLocalDate().toString()
        val now = kyiv.hour * 60 + kyiv.minute
        val windows = _state.value.snapshot?.days.orEmpty()
            .filter { it.dateIso == today && it.group == group }
            .flatMap { it.slots }
            .mapNotNull {
                val s = minutesOf(it.startIso) ?: return@mapNotNull null
                val e = minutesOf(it.endIso) ?: return@mapNotNull null
                s to if (e <= s) e + 24 * 60 else e
            }
        val target = windows.firstOrNull { now >= it.first && now < it.second }?.second
            ?: windows.map { it.first }.filter { it > now }.minOrNull()
            ?: return null
        val left = target - now
        return "%d:%02d".format(left / 60, left % 60)
    }

    fun nextOutageHint(): String? {
        val selected = _state.value.selected ?: return null
        val group = selected.group ?: return null
        val snapshot = _state.value.snapshot ?: return null
        val kyiv = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Kyiv"))
        val today = kyiv.toLocalDate().toString()
        val nowMinutes = kyiv.hour * 60 + kyiv.minute
        val tomorrow = kyiv.toLocalDate().plusDays(1).toString()
        val todaySlots = snapshot.days
            .filter { it.dateIso == today && it.group == group }
            .flatMap { it.slots }

        // If an outage is happening right now, promise a return time instead.
        val active = todaySlots.firstOrNull { slot ->
            val s = minutesOf(slot.startIso) ?: return@firstOrNull false
            val e = minutesOf(slot.endIso) ?: return@firstOrNull false
            s <= nowMinutes && nowMinutes < (if (e <= s) e + 24 * 60 else e)
        }?.let { minutesOf(it.endIso) }
        if (active != null) {
            val remaining = ((active - nowMinutes) + 24 * 60) % (24 * 60)
            if (remaining > 0) {
                return "Світло повернуть о %02d:%02d — ще приблизно %d хв".format(
                    active / 60, active % 60, remaining,
                )
            }
        }
        val todays = todaySlots
            .mapNotNull { minutesOf(it.startIso) }
            .filter { it > nowMinutes }
            .sorted()
            .firstOrNull()
        return when {
            todays != null -> "Наступне вимкнення сьогодні о %02d:%02d (через %d хв)".format(
                todays / 60, todays % 60, todays - nowMinutes,
            )
            else -> {
                val next = snapshot.days
                    .filter { it.dateIso == tomorrow && it.group == group }
                    .flatMap { it.slots }
                    .mapNotNull { minutesOf(it.startIso) }
                    .sorted()
                    .firstOrNull()
                next?.let { "Наступне вимкнення завтра о %02d:%02d".format(it / 60, it % 60) }
            }
        }
    }

    private fun minutesOf(hhmm: String): Int? {
        if (hhmm.length < 5) return null
        val t = hhmm.takeLast(5)
        val h = t.substring(0, 2).toIntOrNull() ?: return null
        val m = t.substring(3, 5).toIntOrNull() ?: return null
        return h * 60 + m
    }

    fun todaySlots(): List<DaySchedule> {
        val today = java.time.LocalDate.now(java.time.ZoneId.of("Europe/Kyiv")).toString()
        val selected = _state.value.selected ?: return emptyList()
        return _state.value.snapshot?.days
            ?.filter { it.dateIso == today && (selected.group == null || it.group == selected.group) }
            ?: emptyList()
    }
}

class ViewModelFactory(private val app: OffOrOnApp) : androidx.lifecycle.ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return MainViewModel(app) as T
    }
}
