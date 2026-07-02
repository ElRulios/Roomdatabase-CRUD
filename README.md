# Gestor de Tareas — Documentación del Proyecto

> Aplicación Android desarrollada con **Jetpack Compose** y **Room Database** que implementa un CRUD completo de tareas personales.

---

## Índice

1. [Tecnologías utilizadas](#tecnologías-utilizadas)
2. [Estructura del proyecto](#estructura-del-proyecto)
3. [Arquitectura utilizada](#arquitectura-utilizada)
4. [Implementación de Room](#implementación-de-room)
5. [Implementación de Jetpack Compose](#implementación-de-jetpack-compose)
6. [Flujo de datos](#flujo-de-datos)
7. [Configuración de compilación](#configuración-de-compilación)

---

## Tecnologías utilizadas

| Tecnología | Versión | Rol |
|---|---|---|
| Kotlin | 2.0.21 | Lenguaje principal |
| Jetpack Compose | BOM 2024.12.01 | Interfaz de usuario declarativa |
| Room Database | 2.6.1 | Persistencia local SQLite |
| ViewModel | 2.8.7 | Gestión del estado y lógica de negocio |
| StateFlow / Kotlin Coroutines | — | Flujos de datos reactivos |
| KSP (Kotlin Symbol Processing) | — | Generación de código para Room |
| Material Design 3 | — | Sistema de diseño visual |
| Android Gradle Plugin | 8.12.3 | Herramienta de compilación |

---

## Estructura del proyecto

```
Roomdatabase-CRUD/
├── app/
│   ├── build.gradle.kts                  ← Dependencias y configuración del módulo
│   └── src/main/java/com/example/roomdatabase_crud/
│       ├── MainActivity.kt               ← Punto de entrada; inicializa DB, Repository y ViewModel
│       │
│       ├── data/                         ← Capa de datos (Room)
│       │   ├── Task.kt                   ← Entidad / tabla "tasks"
│       │   ├── TaskDao.kt                ← Data Access Object (consultas SQL)
│       │   ├── AppDatabase.kt            ← Singleton de Room Database
│       │   └── TaskRepository.kt         ← Abstracción entre DAO y ViewModel
│       │
│       ├── viewmodel/                    ← Capa de lógica de negocio
│       │   ├── TaskViewModel.kt          ← Expone StateFlow y operaciones CRUD
│       │   └── TaskViewModelFactory.kt   ← Factory para inyectar el Repository
│       │
│       └── ui/                           ← Capa de presentación (Compose)
│           ├── TaskScreen.kt             ← Pantalla principal, lista y estadísticas
│           ├── TaskItem.kt               ← Componente de cada tarea en la lista
│           ├── AddEditTaskDialog.kt       ← Diálogo para crear o editar una tarea
│           └── theme/
│               ├── Theme.kt              ← MaterialTheme con soporte dark/light
│               ├── Color.kt              ← Paleta de colores
│               └── Type.kt               ← Tipografía
│
├── build.gradle.kts                      ← Plugins raíz del proyecto
├── settings.gradle.kts
└── gradle.properties
```

---

## Arquitectura utilizada

El proyecto implementa el patrón **MVVM (Model – View – ViewModel)** combinado con el patrón **Repository**, siguiendo las guías oficiales de arquitectura de Android.

```
┌─────────────────────────────────────────────────────────┐
│                     UI LAYER (View)                     │
│  TaskScreen · TaskItem · AddEditTaskDialog              │
│  ↕ collectAsState() / eventos de usuario                │
├─────────────────────────────────────────────────────────┤
│                  VIEWMODEL LAYER                        │
│  TaskViewModel — StateFlow<List<Task>>                  │
│  Operaciones: addTask · updateTask · toggleCompleted    │
│               deleteTask                                │
│  ↕ suspend functions (viewModelScope)                   │
├─────────────────────────────────────────────────────────┤
│                  REPOSITORY LAYER                       │
│  TaskRepository — abstrae el acceso al DAO              │
│  Expone: allTasks: Flow<List<Task>>                     │
│          insert · update · delete                       │
│  ↕ DAO calls                                            │
├─────────────────────────────────────────────────────────┤
│                  DATA LAYER (Room)                      │
│  TaskDao ← consultas SQL →  AppDatabase (SQLite)        │
│  Task (entidad @Entity)                                 │
└─────────────────────────────────────────────────────────┘
```

### Responsabilidades de cada capa

| Capa | Clase | Responsabilidad |
|---|---|---|
| **View** | `TaskScreen`, `TaskItem`, `AddEditTaskDialog` | Renderizar la UI, emitir eventos del usuario |
| **ViewModel** | `TaskViewModel` | Mantener el estado de la UI; ejecutar lógica de negocio; sobrevive rotaciones de pantalla |
| **Repository** | `TaskRepository` | Única fuente de verdad; desacopla el ViewModel del DAO concreto |
| **Data** | `TaskDao`, `AppDatabase`, `Task` | Persistencia SQLite gestionada por Room |

### Inyección de dependencias manual

Dado que el proyecto no usa Hilt/Dagger, la cadena de dependencias se construye manualmente en `MainActivity.kt`:

```kotlin
// MainActivity.kt
val database   = AppDatabase.getInstance(applicationContext)
val repository = TaskRepository(database.taskDao())
val factory    = TaskViewModelFactory(repository)

val viewModel: TaskViewModel = viewModel(factory = factory)
```

`TaskViewModelFactory` es el mecanismo estándar de `ViewModelProvider.Factory` para permitir que el ViewModel reciba parámetros en su constructor.

---

## Implementación de Room

Room es la librería de persistencia de Android que actúa como capa de abstracción sobre SQLite. Está compuesta por tres elementos principales: **Entity**, **DAO** y **Database**.

### 1. Entidad — `Task.kt`

La anotación `@Entity` le indica a Room que esta clase `data class` representa una tabla en la base de datos. Cada propiedad se convierte en una columna.

```kotlin
// data/Task.kt
@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,                              // PK autogenerada
    val title: String,                            // Columna obligatoria
    val completed: Boolean = false,               // Estado de completado (por defecto false)
    val createdAt: Long = System.currentTimeMillis()  // Timestamp de creación
)
```

| Campo | Tipo | Descripción |
|---|---|---|
| `id` | `Int` | Clave primaria, se genera automáticamente al insertar |
| `title` | `String` | Título de la tarea (requerido) |
| `completed` | `Boolean` | Indica si la tarea está terminada |
| `createdAt` | `Long` | Marca de tiempo en milisegundos (epoch Unix) |

---

### 2. DAO — `TaskDao.kt`

El **Data Access Object** define las operaciones de la base de datos mediante anotaciones de Room. Room genera automáticamente la implementación en tiempo de compilación usando KSP.

```kotlin
// data/TaskDao.kt
@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    fun getAllTasks(): Flow<List<Task>>          // Consulta reactiva: emite la lista cada vez que cambia

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: Task)           // Inserta (reemplaza si hay conflicto)

    @Update
    suspend fun updateTask(task: Task)           // Actualiza por PK

    @Delete
    suspend fun deleteTask(task: Task)           // Elimina por PK
}
```

**Puntos clave:**
- `getAllTasks()` devuelve un `Flow<List<Task>>`: Room emite automáticamente una nueva lista cada vez que los datos de la tabla cambian, sin necesidad de polling.
- Las operaciones de escritura (`insert`, `update`, `delete`) son funciones `suspend`, diseñadas para ejecutarse dentro de una coroutine.
- `OnConflictStrategy.REPLACE` garantiza que si se intenta insertar una tarea con un ID ya existente, la fila anterior es reemplazada.

---

### 3. Base de Datos — `AppDatabase.kt`

La clase anotada con `@Database` es el punto de acceso principal a Room. Utiliza el patrón **Singleton** para garantizar que solo exista una instancia de la base de datos durante el ciclo de vida de la app.

```kotlin
// data/AppDatabase.kt
@Database(entities = [Task::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao   // Room genera la implementación concreta del DAO

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "task_database"                 // Nombre del archivo .db en disco
                )
                .fallbackToDestructiveMigration()   // Recrea la BD si cambia la versión del esquema
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
```

**Configuración destacada:**
- `@Volatile` asegura visibilidad inmediata de la instancia entre hilos.
- `synchronized(this)` evita condiciones de carrera al crear la instancia.
- `fallbackToDestructiveMigration()` descarta y recrea la base de datos si se incrementa `version` sin definir una `Migration` explícita.

---

### 4. Repositorio — `TaskRepository.kt`

El repositorio encapsula todas las operaciones sobre el DAO y expone una API limpia al `ViewModel`, haciendo que la capa de presentación sea independiente de los detalles de Room.

```kotlin
// data/TaskRepository.kt
class TaskRepository(private val taskDao: TaskDao) {

    val allTasks: Flow<List<Task>> = taskDao.getAllTasks()   // Flujo reactivo de tareas

    suspend fun insert(task: Task) { taskDao.insertTask(task) }
    suspend fun update(task: Task) { taskDao.updateTask(task) }
    suspend fun delete(task: Task) { taskDao.deleteTask(task) }
}
```

---

## Implementación de Jetpack Compose

Jetpack Compose es el toolkit moderno de Android para construir interfaces de usuario de forma **declarativa**: la UI se describe como funciones que transforman el estado en pantalla.

### ViewModel — `TaskViewModel.kt`

El `ViewModel` es el puente entre el Repository y la UI. Convierte el `Flow` del repositorio en un `StateFlow` para que Compose pueda observarlo eficientemente.

```kotlin
// viewmodel/TaskViewModel.kt
class TaskViewModel(private val repository: TaskRepository) : ViewModel() {

    // Convierte el Flow de Room en un StateFlow observable por Compose
    val allTasks: StateFlow<List<Task>> = repository.allTasks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),   // Se detiene 5s después de que no haya suscriptores
            initialValue = emptyList()
        )

    fun addTask(title: String): Boolean {
        if (title.isBlank()) return false
        viewModelScope.launch { repository.insert(Task(title = title.trim())) }
        return true
    }

    fun updateTask(task: Task, newTitle: String): Boolean {
        if (newTitle.isBlank()) return false
        viewModelScope.launch { repository.update(task.copy(title = newTitle.trim())) }
        return true
    }

    fun toggleCompleted(task: Task) {
        viewModelScope.launch { repository.update(task.copy(completed = !task.completed)) }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch { repository.delete(task) }
    }
}
```

**`SharingStarted.WhileSubscribed(5000)`**: mantiene el flujo activo 5 segundos después de que la pantalla deja de observarlo, evitando recargas innecesarias al rotar el dispositivo.

---

### Pantalla Principal — `TaskScreen.kt`

`TaskScreen` es el composable raíz. Orquesta todos los elementos de la UI usando un `Scaffold` de Material 3.

```kotlin
@Composable
fun TaskScreen(viewModel: TaskViewModel, modifier: Modifier = Modifier) {
    val tasks by viewModel.allTasks.collectAsState()      // Observa el StateFlow
    var showDialog by remember { mutableStateOf(false) }  // Estado local del diálogo
    var editingTask by remember { mutableStateOf<Task?>(null) }

    Scaffold(
        topBar = { /* TopAppBar: "Gestor de Tareas" */ },
        floatingActionButton = {
            FloatingActionButton(onClick = { editingTask = null; showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Agregar Tarea")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TaskStatsHeader(tasks = tasks)   // Cabecera con estadísticas de progreso

            if (tasks.isEmpty()) {
                EmptyState()                  // Estado vacío con mensaje guía
            } else {
                LazyColumn {                  // Lista eficiente (solo renderiza ítems visibles)
                    items(tasks, key = { it.id }) { task ->
                        TaskItem(
                            task = task,
                            onToggleCompleted = { viewModel.toggleCompleted(task) },
                            onEditClick       = { editingTask = task; showDialog = true },
                            onDeleteClick     = { viewModel.deleteTask(task) }
                        )
                    }
                }
            }
        }
    }

    if (showDialog) {
        AddEditTaskDialog(
            task      = editingTask,
            onDismiss = { showDialog = false; editingTask = null },
            onConfirm = { title ->
                if (editingTask == null) viewModel.addTask(title)
                else viewModel.updateTask(editingTask!!, title)
                showDialog = false; editingTask = null
            }
        )
    }
}
```

#### Composable `TaskStatsHeader`

Muestra un resumen del progreso: cuántas tareas están completadas sobre el total, con una barra de progreso animada.

```kotlin
@Composable
fun TaskStatsHeader(tasks: List<Task>) {
    val total     = tasks.size
    val completed = tasks.count { it.completed }
    val progress  = if (total > 0) completed.toFloat() / total else 0f

    Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(6.dp)) {
        // Fondo degradado vertical (primaryContainer → surfaceVariant)
        Column(modifier = Modifier.background(brush = Brush.verticalGradient(...))) {
            Row {
                Column {
                    Text("Mi Progreso", fontWeight = FontWeight.Bold)
                    Text("$completed de $total completadas")
                }
                Text("${(progress * 100).toInt()}%", style = headlineMedium)
            }
            LinearProgressIndicator(progress = progress, strokeCap = StrokeCap.Round)
        }
    }
}
```

---

### Componente de Ítem — `TaskItem.kt`

Cada tarea se representa como una `Card` con animaciones de color al cambiar el estado de completado.

```kotlin
@Composable
fun TaskItem(task: Task, onToggleCompleted, onEditClick, onDeleteClick) {

    // Animación de color: surface ↔ surfaceVariant al completar
    val backgroundColor by animateColorAsState(
        targetValue = if (task.completed) surfaceVariant.copy(alpha = 0.4f) else surface,
        animationSpec = tween(durationMillis = 300)
    )

    Card(colors = CardDefaults.cardColors(containerColor = backgroundColor)) {
        Row {
            Checkbox(
                checked  = task.completed,
                onCheckedChange = { onToggleCompleted() }
            )
            Text(
                text  = task.title,
                style = bodyLarge.copy(
                    // Tachado si está completada
                    textDecoration = if (task.completed) TextDecoration.LineThrough else None
                ),
                color = onSurface.copy(alpha = if (task.completed) 0.5f else 1.0f)
            )
            IconButton(onClick = onEditClick, enabled = !task.completed) {  // Editar
                Icon(Icons.Default.Edit, tint = primary)
            }
            IconButton(onClick = onDeleteClick) {  // Eliminar
                Icon(Icons.Default.Delete, tint = error)
            }
        }
    }
}
```

**Detalles de UX:**
- El botón de editar se deshabilita (`enabled = false`, `alpha = 0.3f`) cuando la tarea está completada.
- El texto usa `TextDecoration.LineThrough` para indicar visualmente las tareas completadas.
- La animación de color usa `tween(300ms)` para una transición suave.

---

### Diálogo de Crear/Editar — `AddEditTaskDialog.kt`

Un único composable maneja tanto la **creación** como la **edición** de tareas. Detecta el modo según si `task` es `null` o no.

```kotlin
@Composable
fun AddEditTaskDialog(task: Task? = null, onDismiss, onConfirm) {
    var title    by remember { mutableStateOf(task?.title ?: "") }  // Precarga si es edición
    var isError  by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }  // Foca el campo al abrir

    AlertDialog(
        title = { Text(if (task == null) "Nueva Tarea" else "Editar Tarea") },
        text  = {
            OutlinedTextField(
                value         = title,
                onValueChange = { title = it; if (it.isNotBlank()) isError = false },
                label         = { Text("Título de la tarea") },
                isError       = isError,
                singleLine    = true,
                modifier      = Modifier.focusRequester(focusRequester)
            )
            if (isError) Text("El título no puede estar vacío", color = error)
        },
        confirmButton = {
            Button(onClick = { if (title.isBlank()) isError = true else onConfirm(title) }) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
```

**Validación de formulario:**
- Si el usuario intenta guardar con el campo vacío, `isError` se pone en `true` y se muestra un mensaje de error debajo del campo.
- El error se limpia automáticamente en cuanto el usuario escribe algo.

---

### Tema — `theme/Theme.kt`

El tema sigue **Material Design 3** y admite colores dinámicos (Android 12+), modo oscuro y modo claro.

```kotlin
@Composable
fun RoomdatabaseCRUDTheme(
    darkTheme    : Boolean = isSystemInDarkTheme(),
    dynamicColor : Boolean = true,          // Usa el color de fondo de pantalla en Android 12+
    content      : @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context)
            else           dynamicLightColorScheme(context)
        darkTheme -> DarkColorScheme    // Purple80 / PurpleGrey80 / Pink80
        else      -> LightColorScheme  // Purple40 / PurpleGrey40 / Pink40
    }
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
```

---

## Flujo de datos

El siguiente diagrama muestra cómo un evento de usuario se propaga desde la UI hasta la base de datos y regresa como actualización reactiva de la pantalla:

```
Usuario toca "Agregar tarea"
         │
         ▼
 TaskScreen: showDialog = true
         │
         ▼
 AddEditTaskDialog: usuario escribe título y presiona "Guardar"
         │
         ▼
 TaskScreen: onConfirm(title) → viewModel.addTask(title)
         │
         ▼
 TaskViewModel.addTask()
   └─ viewModelScope.launch { repository.insert(Task(title)) }
         │
         ▼
 TaskRepository.insert()
   └─ taskDao.insertTask(task)         ← Coroutine suspendida
         │
         ▼
 Room → escribe en SQLite (task_database)
         │
         ▼
 TaskDao.getAllTasks(): Flow emite nueva lista
         │
         ▼
 TaskRepository.allTasks → TaskViewModel.allTasks (StateFlow)
         │
         ▼
 TaskScreen: tasks by viewModel.allTasks.collectAsState()
   └─ Recomposición automática — LazyColumn muestra la nueva tarea
```

---

## Configuración de compilación

### `app/build.gradle.kts`

```kotlin
android {
    compileSdk = 36
    defaultConfig {
        minSdk    = 24    // Android 7.0+
        targetSdk = 36
    }
    buildFeatures { compose = true }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
}

dependencies {
    // Compose BOM (sincroniza versiones de todas las librerías Compose)
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")

    // Room
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")        // Generación de código

    // ViewModel + Compose integration
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
}
```

**Plugins utilizados:**
| Plugin | Propósito |
|---|---|
| `com.android.application` | Compilación del módulo Android |
| `org.jetbrains.kotlin.android` | Soporte de Kotlin para Android |
| `org.jetbrains.kotlin.plugin.compose` | Compilador de Compose (Kotlin 2.0+) |
| `com.google.devtools.ksp` | Procesamiento de anotaciones para Room |

---

*Documento generado a partir del código fuente del proyecto · `Roomdatabase-CRUD` · julio 2026*
