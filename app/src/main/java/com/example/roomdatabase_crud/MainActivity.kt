package com.example.roomdatabase_crud

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.roomdatabase_crud.data.AppDatabase
import com.example.roomdatabase_crud.data.TaskRepository
import com.example.roomdatabase_crud.ui.TaskScreen
import com.example.roomdatabase_crud.ui.theme.RoomdatabaseCRUDTheme
import com.example.roomdatabase_crud.viewmodel.TaskViewModel
import com.example.roomdatabase_crud.viewmodel.TaskViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize Database & Repository
        val database = AppDatabase.getInstance(applicationContext)
        val repository = TaskRepository(database.taskDao())
        val factory = TaskViewModelFactory(repository)

        enableEdgeToEdge()
        setContent {
            RoomdatabaseCRUDTheme {
                val viewModel: TaskViewModel = viewModel(factory = factory)
                TaskScreen(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}