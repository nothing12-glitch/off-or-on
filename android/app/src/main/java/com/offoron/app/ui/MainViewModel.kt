package com.offoron.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.offoron.app.OffOrOnApp
import com.offoron.app.data.model.DaySchedule
import com.offoron.app.data.model.LiveStatus
import com.offoron.app.data.model.ScheduleSnapshot
import com.offoron.app.data.model.UserLocation
import com.offoron.app.notif.OutageNotifier
import com.offoron.app.widget.StatusWidgetReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val locations: List<UserLocation> = emptyList(),
    val selected: UserLocation? = null,
    val snapshot: ScheduleSnapshot? = null,
    val status: LiveStatus? = null,
    val groupMap: Map<Int, com.offoron.app.data.model.PowerState> = emptyMap(),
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

    init {
        loadMap()
        _state.value = _state.value.copy(alertsEnabled = app.alertsEnabled())
        viewModelScope.launch {
            app.locationStore.selectedId.collect { selectedId ->
                val list = locations.value
                val selected = list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
                _state.value = _state.value.copy(selected = selected)
                if (selected != null) refresh(force = false)
                else _state.value = _state.value.copy(loading = false)
            }
        }
        viewModelScope.launch {
            locations.collect { list ->
                val selected = list.firstOrNull { it.id == _state.value.selected?.id } ?: list.firstOrNull()
                _state.value = _state.value.copy(locations = list, selected = selected)
                if (!app.onboardingDone() && list.isNotEmpty()) app.setOnboardingDone(true)
                _state.value = _state.value.copy(showOnboarding = !app.onboardingDone() && list.isEmpty())
            }
        }
    }

    fun loadMap(region: String = "kyiv-city") {
        viewModelScope.launch {
            app.repository.groupMap(region).getOrNull()?.let { map ->
                if (map.isNotEmpty()) {
                    _state.value = _state.value.copy(groupMap = map)
                }
            }
        }
    }

    fun refresh(force: Boolean) {
        val selected = _state.value.selected ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            val scheduleResult = app.repository.schedule(selected.region, forceRefresh = force)
            val statusResult = app.repository.status(selected)
            val mapResult = app.repository.groupMap(selected.region)
            val snapshot = scheduleResult.getOrNull()
            snapshot?.let { app.historyStore.record(it) }
            val newStatus = statusResult.getOrNull()
            newStatus?.let { s ->
                val prev = _state.value.status?.state
                if (app.alertsEnabled() && prev != null && prev != com.offoron.app.data.model.PowerState.UNKNOWN &&
                    s.state != com.offoron.app.data.model.PowerState.UNKNOWN && prev != s.state
                ) {
                    when (s.state) {
                        com.offoron.app.data.model.PowerState.OFF ->
                            OutageNotifier.postNow(app, "Світло вимкнули ⚡",
                                "${selected.name} · група ${selected.groupNumber ?: "?"}")
                        com.offoron.app.data.model.PowerState.ON ->
                            OutageNotifier.postNow(app, "Світло повернули 💡",
                                "${selected.name} · усе гаразд")
                        else -> Unit
                    }
                }
            }
            _state.value = _state.value.copy(
                snapshot = snapshot ?: _state.value.snapshot,
                status = statusResult.getOrNull() ?: _state.value.status,
                groupMap = mapResult.getOrNull()?.ifEmpty { _state.value.groupMap } ?: _state.value.groupMap,
                loading = false,
                error = if (scheduleResult.isFailure && statusResult.isFailure) {
                    "Не вдалося оновити дані. Показано кеш."
                } else null,
            )
            snapshot?.let {
                OutageNotifier.rescheduleFor(app, selected, it.days, app.leadMinutes())
            }
            StatusWidgetReceiver.refreshWidgets(app)
        }
    }

    fun addLocation(name: String, groupNumber: Int?, region: String = "kyiv-city") {
        viewModelScope.launch {
            app.locationStore.upsert(
                UserLocation(
                    id = System.currentTimeMillis().toString(),
                    name = name,
                    region = region,
                    groupNumber = groupNumber,
                )
            )
            refresh(force = true)
        }
    }

    fun removeLocation(id: String) {
        viewModelScope.launch { app.locationStore.remove(id) }
    }

    fun setLeadMinutes(minutes: Int) {
        app.setLeadMinutes(minutes)
        val selected = _state.value.selected ?: return
        _state.value.snapshot?.let {
            OutageNotifier.rescheduleFor(app, selected, it.days, minutes)
        }
    }

    fun setAlerts(enabled: Boolean) {
        app.setAlertsEnabled(enabled)
        _state.value = _state.value.copy(alertsEnabled = enabled)
    }

    fun finishOnboarding(name: String, region: String, groupNumber: Int?) {
        app.setOnboardingDone(true)
        _state.value = _state.value.copy(showOnboarding = false)
        addLocation(name.ifBlank { "Дім" }, groupNumber, region)
    }

    fun skipOnboarding() {
        app.setOnboardingDone(true)
        _state.value = _state.value.copy(showOnboarding = false)
    }

    fun selectLocation(id: String) {
        viewModelScope.launch {
            app.locationStore.select(id)
            refresh(force = true)
        }
    }

    fun statsForSelected(days: Int): List<com.offoron.app.data.DayStats> {
        val group = _state.value.selected?.groupNumber ?: return emptyList()
        return app.historyStore.statsForGroup(group, days)
    }

    fun summaryForSelected(days: Int): Pair<Int, Int> {
        val group = _state.value.selected?.groupNumber ?: return 0 to 0
        return app.historyStore.summary(group, days)
    }

    fun nextOutageHint(): String? {
        val selected = _state.value.selected ?: return null
        val group = selected.groupNumber ?: return null
        val snapshot = _state.value.snapshot ?: return null
        val kyiv = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Kyiv"))
        val today = kyiv.toLocalDate().toString()
        val nowMinutes = kyiv.hour * 60 + kyiv.minute
        val tomorrow = kyiv.toLocalDate().plusDays(1).toString()
        val todays = snapshot.days
            .filter { it.dateIso == today && it.groupNumber == group }
            .flatMap { it.slots }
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
                    .filter { it.dateIso == tomorrow && it.groupNumber == group }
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
        val h = hhmm.substring(0, 2).toIntOrNull() ?: return null
        val m = hhmm.substring(3, 5).toIntOrNull() ?: return null
        return h * 60 + m
    }

    fun todaySlots(): List<DaySchedule> {
        val today = java.time.LocalDate.now().toString()
        val selected = _state.value.selected ?: return emptyList()
        return _state.value.snapshot?.days
            ?.filter { it.dateIso == today && (selected.groupNumber == null || it.groupNumber == selected.groupNumber) }
            ?: emptyList()
    }
}

class ViewModelFactory(private val app: OffOrOnApp) : androidx.lifecycle.ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return MainViewModel(app) as T
    }
}
