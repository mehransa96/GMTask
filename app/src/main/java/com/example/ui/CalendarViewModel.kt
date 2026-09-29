package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Calendar screen: the selected day, its tasks and its daily note. Task actions use TaskViewModel. */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(application: Application) : AndroidViewModel(application) {
    private val container = AppContainer.from(application)
    private val repository = container.taskRepository

    private val _selectedDate = MutableStateFlow(container.todayClock.today.value)
    val selectedDate: StateFlow<JalaliDate> = _selectedDate.asStateFlow()

    val selectedDateTasks: StateFlow<List<TaskEntity>> = _selectedDate
        .flatMapLatest { repository.getTasksByDate(it.formatNumeric(false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val selectedDateNote: StateFlow<NoteEntity?> = _selectedDate
        .flatMapLatest { repository.getNoteByDate(it.formatNumeric(false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun setSelectedDate(date: JalaliDate) {
        _selectedDate.value = date
    }

    fun saveDailyNote(date: String, content: String) {
        viewModelScope.launch { repository.saveDailyNote(date, content) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
