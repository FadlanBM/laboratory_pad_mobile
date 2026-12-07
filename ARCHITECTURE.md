# Android Clean Architecture & MVVM Guide - Manajemen Siswa Laboran

Dokumen ini merupakan panduan arsitektur standar produksi (*production-grade*) untuk pengembangan aplikasi Android Native **Manajemen Siswa Laboratorium** menggunakan **Kotlin**, **XML (View Binding)**, **Clean Architecture**, **MVVM (Model-View-ViewModel)**, **Kotlin Coroutines & StateFlow**, serta **Dependency Injection**.

## Login API

Login menggunakan `POST /api/login` dengan email dan kata sandi. Hanya akun dengan `role` `admin` dan `status` `aktif` diterima. Token disimpan di memori selama proses aplikasi berjalan; login diperlukan kembali setelah aplikasi ditutup.

Alamat default debug `http://127.0.0.1:8000/api/` memerlukan perangkat terhubung USB dan `adb reverse tcp:8000 tcp:8000`. Untuk mengakses server melalui jaringan, bangun dengan `./gradlew :app:assembleDebug -PAPI_BASE_URL=http://ALAMAT_SERVER:8000/api/` dan pastikan server menerima koneksi dari perangkat. HTTP hanya diizinkan untuk build debug; gunakan URL HTTPS untuk release. Dokumentasi Postman hanya menyediakan alamat localhost, bukan server publik.

---

## Daftar Isi
1. [Arsitektur Tingkat Tinggi: Clean Architecture + MVVM](#1-arsitektur-tingkat-tinggi-clean-architecture--mvvm)
2. [Folder Structure: Package by Feature](#2-folder-structure-package-by-feature)
3. [Pemisahan Tanggung Jawab (Separation of Concerns)](#3-pemisahan-tanggung-jawab-separation-of-concerns)
4. [Operasi Asinkron & State Management (Coroutines, StateFlow)](#4-operasi-asinkron--state-management-coroutines-stateflow)
5. [Dependency Injection (AppContainer & ViewModel Factory)](#5-dependency-injection-appcontainer--viewmodel-factory)
6. [Contoh Implementasi Lengkap (Feature Siswa / Student)](#6-contoh-implementasi-lengkap-feature-siswa--student)
7. [Ringkasan Prinsip Senior Android Engineer](#7-ringkasan-prinsip-senior-android-engineer)

---

## 1. Arsitektur Tingkat Tinggi: Clean Architecture + MVVM

Arsitektur ini membagi sistem ke dalam 3 lapisan utama dengan aturan ketergantungan searah (*Dependency Rule*): **Lapisan luar bergantung pada lapisan dalam; lapisan dalam tidak mengenal lapisan luar.**

```
+-------------------------------------------------------------------------+
|                          PRESENTATION LAYER                             |
|  - MainActivity / Fragment (View Binding: ActivityMainBinding)          |
|  - StudentListViewModel                                                 |
|  - StudentListUiState (Immutable) & StudentListUiEvent (Single-shot)    |
|  - StudentAdapter (ListAdapter + DiffUtil)                              |
+------------------------------------+------------------------------------+
                                     |
                                     v (memanggil)
+-------------------------------------------------------------------------+
|                            DOMAIN LAYER                                 |
|  - Pure Kotlin (Bebas dari dependensi Android SDK / framework)          |
|  - Use Cases: GetStudentsUseCase, AddStudentUseCase, DeleteStudentUseCase|
|  - Domain Entity: Student                                               |
|  - Repository Contract: StudentRepository (Interface)                  |
+------------------------------------+------------------------------------+
                                     ^
                                     | (mengimplementasikan kontrak)
+------------------------------------+------------------------------------+
|                             DATA LAYER                                  |
|  - StudentRepositoryImpl                                                |
|  - Local Data Source: Room Database (AppDatabase, StudentDao)           |
|  - Room Entity: StudentEntity                                           |
|  - Mappers: StudentMapper (StudentEntity <-> Student)                   |
+-------------------------------------------------------------------------+
```

### Arah Aliran Data (Unidirectional Data Flow)
1. **User Action**: Pengguna mengisi NIS, Nama, Kelas dan menekan tombol "Daftarkan Siswa".
2. **ViewModel Event**: `MainActivity` memanggil `viewModel.addStudent(nis, name, className)`.
3. **Use Case Execution**: `AddStudentUseCase` memvalidasi input bisnis (tidak boleh kosong/whitespace).
4. **Repository Invocation**: Use Case memanggil antarmuka `StudentRepository`.
5. **Data Source Persistence**: `StudentRepositoryImpl` menyimpan data ke Room via `StudentDao.insertStudent()`.
6. **Reactive Stream**: Room DAO secara otomatis memancarkan daftar terbaru melalui `Flow<List<StudentEntity>>`.
7. **Mapping**: Mapper mengonversi `StudentEntity` ke domain model `Student`.
8. **UI State Update**: `StudentListViewModel` menerima domain model dan memperbarui `StateFlow<StudentListUiState>`.
9. **UI Rendering**: `MainActivity` mengamati `StateFlow` via `repeatOnLifecycle(Lifecycle.State.STARTED)` dan memperbarui RecyclerView.

---

## 2. Folder Structure: Package by Feature

Pendekatan **Package by Feature** mengelompokkan kode berdasarkan modul fungsional bisnis aplikasi (**Siswa / Student**), bukan berdasarkan kategori file teknis.

```text
com.example.laboratory_pad/
├── LaboratoryPadApp.kt                   # Application class menginisialisasi AppContainer
├── MainActivity.kt                       # Entry Activity (View Binding & StateFlow collector)
│
├── core/                                 # Komponen lintas fitur & utilitas bersama
│   ├── common/
│   │   ├── Resource.kt                   # Sealed interface Resource<T> (Success, Error, Loading)
│   │   └── DispatcherProvider.kt         # Abstraksi Coroutine Dispatchers untuk Unit Testing
│   ├── database/
│   │   └── AppDatabase.kt                # Konfigurasi Room Database global
│   └── di/
│       └── AppContainer.kt               # Dependency Injection Container & Service Locator
│
├── feature/                              # Modul Fitur Aplikasi
│   └── student/                          # Fitur Manajemen Siswa Laboran
│       ├── data/                         # Data Layer
│       │   ├── datasource/local/
│       │   │   ├── StudentEntity.kt      # Tabel SQLite (Room Entity)
│       │   │   └── StudentDao.kt         # Query DAO (Room DAO)
│       │   ├── mapper/
│       │   │   └── StudentMapper.kt      # Konversi Entity <-> Domain Model
│       │   └── repository/
│       │       └── StudentRepositoryImpl.kt # Implementasi kontrak StudentRepository
│       │
│       ├── domain/                       # Domain Layer (Pure Kotlin)
│       │   ├── model/
│       │   │   └── Student.kt            # Entity Bisnis Siswa
│       │   ├── repository/
│       │   │   └── StudentRepository.kt  # Abstraksi Kontrak Repository
│       │   └── usecase/
│       │       ├── GetStudentsUseCase.kt # Use Case mengambil daftar siswa reaktif
│       │       └── ManageStudentUseCases.kt # AddStudentUseCase & DeleteStudentUseCase
│       │
│       └── presentation/                 # Presentation Layer (MVVM)
│           └── list/
│               ├── StudentListUiState.kt # Immutable State & Single-shot Events
│               ├── StudentListViewModel.kt # ViewModel + Factory
│               └── StudentAdapter.kt     # ListAdapter + DiffUtil
│
└── res/layout/                           # XML Layouts
    ├── activity_main.xml                 # Form pendaftaran + RecyclerView siswa
    └── item_student.xml                  # Card item data siswa praktikan
```

---

## 3. Pemisahan Tanggung Jawab (Separation of Concerns)

| Komponen | Boleh Dilakukan (*Do*) | Dilarang Keras (*Don't*) |
| :--- | :--- | :--- |
| **MainActivity** | Inisialisasi View Binding (`ActivityMainBinding`), mengamati `uiState` dan `uiEvent`, menangani WindowInsets, menampilkan Toast. | Menjalankan validasi bisnis NIS/nama, mengakses Room DAO langsung, memproses thread manual. |
| **StudentListViewModel** | Mengelola `StateFlow<StudentListUiState>`, meluncurkan coroutines via `viewModelScope`, memanggil Use Case. | Menyimpan referensi `Context` atau `View` (mencegah memory leak), mengetahui SQLite/Room. |
| **Use Cases** | Memvalidasi integritas data bisnis (NIS, Nama, Kelas), memanggil abstraksi `StudentRepository`. | Menyimpan UI State, memanipulasi framework Android, bergantung pada SQLite atau REST API langsung. |
| **StudentRepository** | Mengkoordinasikan sumber data (Room DB, remote sync jika ada), mengekspos `Flow<List<Student>>`. | Mengetahui layout XML, mengarahkan navigasi, menampilkan dialog/toast. |
| **StudentDao** | Melakukan query SQL Room murni (`INSERT`, `SELECT`, `DELETE`). | Mengandung logika bisnis domain, mengetahui entitas UI. |

---

## 4. Operasi Asinkron & State Management (Coroutines, StateFlow)

### A. Pola UI State & Single-shot UI Event
```kotlin
// StudentListUiState.kt
data class StudentListUiState(
    val students: List<Student> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

// Single-shot Event untuk notifikasi sekali tampil (Toast/SnackBar)
sealed interface StudentListUiEvent {
    data class ShowMessage(val message: String) : StudentListUiEvent
}
```

### B. ViewModel Implementation
```kotlin
class StudentListViewModel(
    private val getStudentsUseCase: GetStudentsUseCase,
    private val addStudentUseCase: AddStudentUseCase,
    private val deleteStudentUseCase: DeleteStudentUseCase,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentListUiState())
    val uiState: StateFlow<StudentListUiState> = _uiState.asStateFlow()

    private val _uiEvent = Channel<StudentListUiEvent>(Channel.BUFFERED)
    val uiEvent: Flow<StudentListUiEvent> = _uiEvent.receiveAsFlow()

    init {
        observeStudents()
    }

    private fun observeStudents() {
        viewModelScope.launch {
            getStudentsUseCase()
                .flowOn(dispatchers.io)
                .catch { cause ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = cause.localizedMessage) }
                }
                .collect { list ->
                    _uiState.update { it.copy(students = list, isLoading = false, errorMessage = null) }
                }
        }
    }

    fun addStudent(nis: String, name: String, className: String) {
        viewModelScope.launch(dispatchers.io) {
            when (val result = addStudentUseCase(nis, name, className)) {
                is Resource.Success -> _uiEvent.send(StudentListUiEvent.ShowMessage("Data siswa berhasil ditambahkan"))
                is Resource.Error -> _uiEvent.send(StudentListUiEvent.ShowMessage(result.message))
                is Resource.Loading -> Unit
            }
        }
    }
}
```

### C. Konsumsi State di XML Activity (Lifecycle-Safe)
```kotlin
lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        launch {
            viewModel.uiState.collect { state ->
                binding.progressBar.isVisible = state.isLoading
                binding.emptyView.isVisible = !state.isLoading && state.students.isEmpty()
                binding.studentsRecyclerView.isVisible = !(!state.isLoading && state.students.isEmpty())
                adapter.submitList(state.students)
            }
        }
        launch {
            viewModel.uiEvent.collect { event ->
                when (event) {
                    is StudentListUiEvent.ShowMessage -> Toast.makeText(this@MainActivity, event.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
```

---

## 5. Dependency Injection (AppContainer & ViewModel Factory)

Arsitektur dependency injection menggunakan pola **AppContainer** yang menyediakan dependensi aplikasi secara terstruktur, kuat terhadap perubahan compiler, dan memfasilitasi testability.

```kotlin
// Injeksi ViewModel via Factory pada MainActivity:
private val viewModel: StudentListViewModel by viewModels {
    StudentListViewModel.Factory((application as LaboratoryPadApp).container)
}
```

---

## 6. Contoh Implementasi Lengkap (Feature Siswa / Student)

### Domain Model
```kotlin
data class Student(
    val id: Long = 0,
    val nis: String,
    val name: String,
    val className: String,
    val registeredAt: Long
)
```

### Repository Contract
```kotlin
interface StudentRepository {
    fun observeStudents(): Flow<List<Student>>
    suspend fun addStudent(nis: String, name: String, className: String): Resource<Unit>
    suspend fun deleteStudent(id: Long): Resource<Unit>
}
```

### Use Case Validasi
```kotlin
class AddStudentUseCase(private val repository: StudentRepository) {
    suspend operator fun invoke(nis: String, name: String, className: String): Resource<Unit> {
        if (nis.trim().isBlank()) return Resource.Error("NIS/NIM siswa wajib diisi")
        if (name.trim().isBlank()) return Resource.Error("Nama siswa wajib diisi")
        if (className.trim().isBlank()) return Resource.Error("Kelas/Kelompok wajib diisi")
        return repository.addStudent(nis.trim(), name.trim(), className.trim())
    }
}
```

---

## 7. Ringkasan Prinsip Senior Android Engineer

1. **Ubiquitous Language**: Nama modul, tabel, Use Case, dan ViewModel wajib merefleksikan domain bisnis nyata (**Siswa Praktikan Laboratorium**).
2. **Unidirectional Data Flow (UDF)**: Data mengalir dari Room $
ightarrow$ Repository $
ightarrow$ ViewModel $
ightarrow$ UI State $
ightarrow$ XML. User intent mengalir dari UI $
ightarrow$ ViewModel $
ightarrow$ UseCase.
3. **Single Source of Truth (SSOT)**: Database Room adalah satu-satunya sumber kebenaran data siswa. UI tidak pernah mengedit list memori lokal secara manual, melainkan mengamati `Flow` database.
4. **Immutability**: UI State diekspos sebagai immutable `StateFlow<StudentListUiState>` untuk mencegah mutasi state yang tidak terprediksi.
5. **Pure Domain Layer**: Tidak ada dependensi framework Android pada `feature/student/domain/`, memungkinkan unit test berjalan cepat tanpa emulator.
