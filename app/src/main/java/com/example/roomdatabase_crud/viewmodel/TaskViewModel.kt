package com.example.roomdatabase_crud.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roomdatabase_crud.data.Task
import com.example.roomdatabase_crud.data.TaskRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TaskViewModel(private val repository: TaskRepository) : ViewModel() {

    val allTasks: StateFlow<List<Task>> = repository.allTasks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addTask(title: String): Boolean {
        if (title.isBlank()) return false
        viewModelScope.launch {
            repository.insert(Task(title = title.trim()))
        }
        return true
    }

    fun updateTask(task: Task, newTitle: String): Boolean {
        if (newTitle.isBlank()) return false
        viewModelScope.launch {
            repository.update(task.copy(title = newTitle.trim()))
        }
        return true
    }

    fun toggleCompleted(task: Task) {
        viewModelScope.launch {
            repository.update(task.copy(completed = !task.completed))
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            repository.delete(task)
        }
    }
}
