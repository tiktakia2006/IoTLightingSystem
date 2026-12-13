package ua.kpi.practical_example_8.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.repository.SampleLamps
import ua.kpi.practical_example_7.viewmodel.LightingViewModel
import ua.kpi.practical_example_8.data.LightingDatabase
import ua.kpi.practical_example_8.data.MeasurementRecord
import ua.kpi.practical_example_8.data.MeasurementRepository
import ua.kpi.practical_example_8.data.MeasurementStats
import ua.kpi.practical_example_8.data.RoomLampRepository
import ua.kpi.practical_example_8.data.toEntity
import ua.kpi.practical_example_8.data.toModel

class RoomLampsViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = LightingDatabase.get(application).lampDao()
    private val zoneFilter = MutableStateFlow<String?>(null)

    val lamps: StateFlow<List<Lamp>> = dao.observeAll()
        .map { list -> list.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val selectedZone: StateFlow<String?> = zoneFilter

    val filtered: StateFlow<List<Lamp>> = combine(lamps, zoneFilter) { list, zone ->
        if (zone == null) list else list.filter { it.zone == zone }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addSample() {
        viewModelScope.launch {
            val count = dao.count()
            val base = SampleLamps.all[count % SampleLamps.all.size]
            dao.insert(base.copy(id = 0, name = "${base.name} №${count + 1}").toEntity())
        }
    }

    fun delete(lamp: Lamp) {
        viewModelScope.launch { dao.deleteById(lamp.id) }
    }

    fun brighter(lamp: Lamp) {
        viewModelScope.launch {
            val value = (lamp.brightnessPercent + 10).coerceAtMost(100)
            dao.update(lamp.copy(brightnessPercent = value).toEntity())
        }
    }

    fun selectZone(zone: String?) {
        zoneFilter.value = zone
    }
}

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val database = LightingDatabase.get(application)
    private val repository = MeasurementRepository(database.lampDao(), database.measurementDao())

    val records: StateFlow<List<MeasurementRecord>> = repository.records
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stats: StateFlow<MeasurementStats> = repository.stats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeasurementStats(0, 0.0, 0.0, 0.0))

    fun record() {
        viewModelScope.launch { repository.recordAll() }
    }

    fun clear() {
        viewModelScope.launch { repository.clear() }
    }
}

class RoomLightingViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val repository = RoomLampRepository(LightingDatabase.get(application).lampDao())
        return LightingViewModel(repository) as T
    }
}
