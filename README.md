### Branches
This project is divided into four distinct branches, each representing a different stage of Dependency Injection evolution:

- `manual-di` branch
The foundation of DI. Dependencies are managed manually using a custom AppContainer class to share objects across the application.

- `di` branch
Implementation of a custom Service Locator to manage and provide dependencies, reducing boilerplate compared to the pure container approach.

- `koin` branch
Migrating to Koin, using a pure Kotlin DSL for a lightweight, developer-friendly injection process without code generation.

- `hilt` branch
The industry standard. Implementing Hilt to leverage Dagger's power with Android-specific wrappers and compile-time validation.

# Dependency Injection in Android: From Service Locator to AppContainer

**A practical guide to implementing clean, testable, and maintainable architecture in Android applications.**

---

## Table of Contents

### Part I: Fundamentals
1. [Overview](#overview)
2. [The Problem: Tight Coupling](#the-problem-tight-coupling)
3. [Three Approaches to Dependency Management](#three-approaches-to-dependency-management)
4. [Service Locator Pattern](#service-locator-pattern)
5. [Dependency Injection Pattern](#dependency-injection-pattern)
6. [Constructor vs. Field Injection](#constructor-vs-field-injection)
7. [Practical Implementation: AppContainer](#practical-implementation-appcontainer)
8. [Android Application Class Setup](#android-application-class-setup)
9. [Testing with Dependency Injection](#testing-with-dependency-injection)
10. [Common Pitfalls and Solutions](#common-pitfalls-and-solutions)
11. [Progression: Service Locator → AppContainer → Hilt](#progression-service-locator--appcontainer--hilt)

### Part II: Automating with Hilt & Alternatives
12. [Day 2: Automating Dependency Injection with Hilt](#day-2-automating-dependency-injection-with-hilt)
13. [Setting Up Hilt: Gradle Dependencies](#setting-up-hilt-gradle-dependencies)
14. [Hilt Core Concepts](#hilt-core-concepts)
15. [Basic Hilt Setup: @Inject on Constructors](#basic-hilt-setup-inject-on-constructors)
16. [Hilt Modules: Providing Complex Dependencies](#hilt-modules-providing-complex-dependencies)
17. [Using Interfaces with @Binds](#using-interfaces-with-binds)
18. [Handling Multiple Implementations: Qualifiers](#handling-multiple-implementations-qualifiers)
19. [Hilt Components and Scopes](#hilt-components-and-scopes)
20. [Field Injection in Activities](#field-injection-in-activities-legacy-pattern)
21. [Generated Code Example](#generated-code-example)
22. [Alternative: Koin (Runtime Dependency Injection)](#alternative-koin-runtime-dependency-injection)
23. [Interview Questions & Answers](#interview-questions--answers)
24. [Important Notes & Common Pitfalls](#important-notes--common-pitfalls)
25. [Key Concepts to Research](#key-concepts-to-research)

---

## Overview

**One-line summary:** Dependency Injection (DI) is a design pattern that supplies a class's dependencies from the outside rather than having the class create them internally, enabling code reusability, testability, and loose coupling.

In the context of a Movies application, instead of a `MoviesRepository` creating its own database and API instances, we pass them in. This simple shift unlocks tremendous testing flexibility and code clarity.

---

## The Problem: Tight Coupling

### What is a Dependency?

A **dependency** is any class or object that another class requires to function.

**Example:**

```kotlin
data class Engine(val manufacture: String, val power: Int)

data class Car(val engine: Engine, val numberOfWheels: Int)
```

Here, `Car` depends on `Engine`. The `Car` class cannot function without a reference to an `Engine` instance.

### The Three Problems with Creating Dependencies Internally

#### Approach 1: The Class Creates Its Own Dependencies

```kotlin
class MoviesRemoteDataSource {
    // ❌ PROBLEM: Hard dependency created inside the constructor
    private val moviesService: MoviesService = Network.moviesService

    suspend fun getAllMovies(): Result<List<Movie>> {
        val response = moviesService.getMovies()
        if (response.isSuccessful) {
            val movies = response.body()?.results ?: emptyList()
            return Result.success(movies)
        } else {
            val e = Exception("Failed to fetch movies: ${response.code()} ${response.message()}")
            return Result.failure(e)
        }
    }
}
```

**Problems with this approach:**

| Problem | Impact |
|---------|--------|
| **Tight Coupling** | `MoviesRemoteDataSource` is tightly bound to `Network.moviesService`. Changing how the service is created requires editing this class. |
| **Hard Dependencies** | The dependency is hardcoded; there's no way to inject a different implementation. |
| **Violates Single Responsibility** | The class is responsible for both its business logic AND creating its dependencies. |
| **Testing Nightmare** | You cannot pass in a mock `MoviesService` for testing. You're forced to test with the real network service. |
| **No Flexibility** | If you want to use a different API endpoint or service implementation in another context, you're stuck. |

---

## Three Approaches to Dependency Management

### Comparison Table

| Approach | How It Works | Pros | Cons | Best For |
|----------|-------------|------|------|----------|
| **Class Creates Dependencies** | Class instantiates its own dependencies internally | Simple, straightforward | Tight coupling, hard to test, SRP violation | Quick prototypes only |
| **Service Locator** | A central registry provides dependencies on demand | Decouples creation logic from usage | Hidden dependencies, testing requires modifying the locator, harder to trace data flow | Legacy systems, simple apps with limited DI needs |
| **Dependency Injection** | Dependencies passed to constructor or fields | Explicit, testable, loose coupling, follows SOLID | Requires more setup code, factory/container classes needed | Production apps, complex architectures, enterprise code |

---

## Service Locator Pattern

### What It Is

A **Service Locator** is a singleton class that acts as a central registry. It creates and stores all dependencies, then provides them on demand.

### How It Works

```kotlin
import com.example.architecturestartercode.data.movie.datasource.local.MoviesDao
import com.example.architecturestartercode.data.movie.datasource.remote.MoviesService
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class ServiceLocator(private val application: Application) {

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.themoviedb.org/3/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    fun provideMoviesDao(): MoviesDao {
        return AppDatabase.getInstance(application).moviesDao()
    }

    fun provideMoviesService(): MoviesService {
        return retrofit.create(MoviesService::class.java)
    }

    fun provideMoviesLocalDataSource(): MoviesLocalDataSource {
        return MoviesLocalDataSource(provideMoviesDao())
    }

    fun provideMoviesRemoteDataSource(): MoviesRemoteDataSource {
        return MoviesRemoteDataSource(provideMoviesService())
    }

    fun provideMoviesRepository(): MoviesRepository {
        return MoviesRepository(
            provideMoviesRemoteDataSource(),
            provideMoviesLocalDataSource()
        )
    }
}
```

### Updated Classes Using Service Locator

**Local Data Source:**

```kotlin
class MoviesLocalDataSource(private val moviesDao: MoviesDao) {

    suspend fun insertMovie(movie: Movie) {
        moviesDao.insertMovies(movie)
    }

    suspend fun deleteMovie(movie: Movie) {
        moviesDao.deleteMovies(movie)
    }

    fun getAllMovies(): LiveData<List<Movie>> {
        return moviesDao.getAllMovies()
    }
}
```

**Remote Data Source:**

```kotlin
class MoviesRemoteDataSource(private val moviesService: MoviesService) {

    suspend fun getAllMovies(): Result<List<Movie>> {
        val response = moviesService.getMovies()
        if (response.isSuccessful) {
            val movies = response.body()?.results ?: emptyList()
            return Result.success(movies)
        } else {
            val e = Exception("Failed to fetch movies: ${response.code()} ${response.message()}")
            return Result.failure(e)
        }
    }
}
```

**Repository:**

```kotlin
class MoviesRepository(
    private val remoteDataSource: MoviesRemoteDataSource,
    private val localDataSource: MoviesLocalDataSource
) {

    suspend fun getAllMovies(): Result<List<Movie>> {
        return remoteDataSource.getAllMovies()
    }

    suspend fun insertMovieToFav(movie: Movie) {
        localDataSource.insertMovie(movie)
    }

    suspend fun deleteMovieFromFav(movie: Movie) {
        localDataSource.deleteMovie(movie)
    }

    fun getAllFavMovies(): LiveData<List<Movie>> {
        return localDataSource.getAllMovies()
    }
}
```

### ⚠️ Senior Note: Service Locator Drawbacks

Service Locator works but has subtle drawbacks:

1. **Hidden Dependencies**: Looking at a class constructor, you don't see what it depends on—the locator hides the dependency graph.
2. **Testing Complications**: To mock a dependency for testing, you must modify the Service Locator itself, which can leak test configuration into production code.
3. **Harder to Trace**: Following the data flow from request to database requires jumping through the locator, making code harder to understand.

**Better to use:** Dependency Injection via constructor, which makes dependencies explicit and testable without central modification.

---

## Dependency Injection Pattern

### Core Principle

**Dependencies are supplied as parameters** rather than being obtained by the class instance itself.

```kotlin
// ❌ WITHOUT Dependency Injection (class obtains dependencies itself)
class Car {
    val engine = Engine()  // Hard dependency
}

// ✅ WITH Dependency Injection (dependencies supplied externally)
class Car(val engine: Engine)  // Dependency supplied as parameter
```

### Benefits of Dependency Injection

| Benefit | Why It Matters |
|---------|----------------|
| **Reusability** | Pass different implementations without changing the class. Use the same `Car` with electric or gas engines. |
| **Easy Testing** | Pass test doubles (mocks, stubs, fakes) to verify behavior in isolation. |
| **Loose Coupling** | Classes depend on abstractions, not concrete implementations. |
| **Explicit Dependencies** | Reading the constructor signature tells you exactly what the class needs. |
| **Flexibility** | Swap implementations at runtime or for different contexts. |

---

## Constructor vs. Field Injection

### Constructor Injection

**Definition:** Dependencies are passed to the class constructor.

```kotlin
class MoviesRepository(
    private val remoteDataSource: MoviesRemoteDataSource,
    private val localDataSource: MoviesLocalDataSource
) {
    // Use remoteDataSource and localDataSource here
}
```

**Advantages:**

- ✅ Dependencies are explicit in the signature.
- ✅ Immutable (use `val`).
- ✅ Class is ready to use immediately after instantiation.
- ✅ Easy to mock for testing.

**Best for:** Almost everything. Default choice.

---

### Field Injection (Setter Injection)

**Definition:** Dependencies are set on public fields or via setter methods after the class is instantiated.

```kotlin
class MyActivity : AppCompatActivity() {
    // ❌ NOT IDEAL: Mutable, depends on setter being called
    lateinit var repository: MoviesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = // injected here
    }
}
```

**Disadvantages:**

- ❌ Dependencies are not explicit; reading the class signature doesn't reveal what it needs.
- ❌ Field is mutable (`var`), making the object's state unpredictable.
- ❌ Null-pointer exceptions can occur if the dependency is never set.
- ❌ Harder to test—the setter must be called before using the object.
- ❌ Object is incomplete immediately after instantiation.

**When it's necessary:** Android framework classes (Activities, Fragments) that are instantiated by the system, so constructor injection is impossible.

**For Activities, prefer using a factory and `viewModel()` helper:**

```kotlin
// In Activity/Fragment
val viewModel = viewModel<AllMoviesViewModel>(factory = factory)
```

---

## Practical Implementation: AppContainer

As applications grow, a centralized `ServiceLocator` becomes cumbersome. The **AppContainer** pattern is a more organized approach—essentially a module-specific or app-wide dependency container.

### The AppContainer Class

```kotlin
import com.example.architecturestartercode.data.db.AppDatabase
import com.example.architecturestartercode.data.movie.MoviesRepository
import com.example.architecturestartercode.data.movie.datasource.local.MoviesDao
import com.example.architecturestartercode.data.movie.datasource.local.MoviesLocalDataSource
import com.example.architecturestartercode.data.movie.datasource.remote.MoviesRemoteDataSource
import com.example.architecturestartercode.data.movie.datasource.remote.MoviesService
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class AppContainer(private val application: Application) {

    // ✅ Lazy initialization: Retrofit and database instances are created only when first accessed
    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.themoviedb.org/3/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    private val moviesService: MoviesService by lazy {
        retrofit.create(MoviesService::class.java)
    }

    private val moviesDao: MoviesDao by lazy {
        AppDatabase.getInstance(context = application).moviesDao()
    }

    private val localDataSource by lazy {
        MoviesLocalDataSource(moviesDao)
    }

    private val remoteDataSource by lazy {
        MoviesRemoteDataSource(moviesService)
    }

    // ✅ Public interface: provides the repository
    val moviesRepository by lazy {
        MoviesRepository(remoteDataSource, localDataSource)
    }
}
```

### Key Pattern: Lazy Initialization

```kotlin
private val retrofit: Retrofit by lazy {
    // This block runs ONLY the first time retrofit is accessed
    Retrofit.Builder()
        .baseUrl("https://api.themoviedb.org/3/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
}
```

**Why `lazy`?** Defers expensive initialization until it's actually needed, improving app startup time.

---

## Android Application Class Setup

To make the `AppContainer` accessible throughout your app, define it in your custom `Application` class.

### Create the Application Class

```kotlin
import android.app.Application
import com.example.architechturestartercode.di.AppContainer

class MoviesApplication : Application() {

    // ✅ Singleton pattern: single instance across app lifecycle
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Initialize the container once, on app startup
        appContainer = AppContainer(application = this)
    }
}
```

### Register in AndroidManifest.xml

```xml
<application
    android:name=".MoviesApplication"
    android:icon="@mipmap/ic_launcher"
    android:label="@string/app_name"
    ...>
    <!-- Activities and other components -->
</application>
```

### Access in Activities

```kotlin
class AllMoviesActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Access the container via the Application instance
        val appContainer = (application as MoviesApplication).appContainer

        // Use it to create the ViewModel factory
        val factory = AllMoviesViewModelFactory(appContainer.moviesRepository)
        val viewModel = viewModel<AllMoviesViewModel>(factory = factory)

        setContent {
            AllMoviesScreen(viewModel)
        }
    }
}
```

---

## Testing with Dependency Injection

Dependency Injection transforms testing from painful to trivial.

### Example: Testing without DI (Difficult)

```kotlin
// ❌ Without DI: Cannot easily mock MoviesService
class MoviesRemoteDataSourceTest {
    @Test
    fun testGetAllMovies_failure() {
        // We're forced to use the real Network.moviesService
        // or modify Network globally—bad practices
        val dataSource = MoviesRemoteDataSource()
        // Hard to test failure scenarios
    }
}
```

### Example: Testing with DI (Easy)

```kotlin
// ✅ With constructor injection: Pass a mock
class MoviesRemoteDataSourceTest {

    private val mockService = mockk<MoviesService>()
    private val dataSource = MoviesRemoteDataSource(mockService)

    @Test
    fun testGetAllMovies_success() {
        val mockResponse = Response.success(MoviesResponse(results = listOf(mockMovie)))
        coEvery { mockService.getMovies() } returns mockResponse

        runBlocking {
            val result = dataSource.getAllMovies()
            assert(result.isSuccess)
        }
    }

    @Test
    fun testGetAllMovies_failure() {
        val mockResponse = Response.error<MoviesResponse>(
            500,
            "Internal Server Error".toResponseBody()
        )
        coEvery { mockService.getMovies() } returns mockResponse

        runBlocking {
            val result = dataSource.getAllMovies()
            assert(result.isFailure)
        }
    }
}
```

### Creating a Test Container

For integration tests, create a test-specific container:

```kotlin
class TestAppContainer(private val application: Application) {

    // Use in-memory database for tests
    private val testDatabase by lazy {
        Room.inMemoryDatabaseBuilder(
            application,
            AppDatabase::class.java
        ).build()
    }

    private val moviesDao by lazy {
        testDatabase.moviesDao()
    }

    // Mock the remote service
    val mockMoviesService = mockk<MoviesService>()

    val moviesRepository by lazy {
        MoviesRepository(
            MoviesRemoteDataSource(mockMoviesService),
            MoviesLocalDataSource(moviesDao)
        )
    }
}
```

---

## Common Pitfalls and Solutions

### Pitfall 1: Circular Dependencies

**Problem:**

```kotlin
class A(b: B)
class B(a: A)  // Circular reference
```

**Solution:** Introduce an abstraction or refactor to break the cycle.

```kotlin
interface Dependency { }
class A(dep: Dependency)
class B(dep: Dependency)
```

---

### Pitfall 2: God Container

**Problem:** AppContainer grows to manage too many unrelated dependencies.

**Solution:** Organize into feature-specific containers.

```kotlin
// Instead of one massive AppContainer
class MoviesContainer(app: Application) { /* movies deps */ }
class UserContainer(app: Application) { /* user deps */ }

class AppContainer(app: Application) {
    val moviesContainer = MoviesContainer(app)
    val userContainer = UserContainer(app)
}
```

---

### Pitfall 3: Field Injection in Activities (NullPointerException Risk)

**Problem:**

```kotlin
class MyActivity : AppCompatActivity() {
    lateinit var repository: MoviesRepository  // ❌ Might never be set
}
```

**Solution:** Use constructor-injectable ViewModel pattern.

```kotlin
class MyActivity : AppCompatActivity() {
    private val viewModel: AllMoviesViewModel by viewModel {
        AllMoviesViewModelFactory(
            (application as MoviesApplication).appContainer.moviesRepository
        )
    }
}
```

---

### Pitfall 4: Modifying AppContainer for Tests

**Problem:** Leaking test code into production container.

```kotlin
class AppContainer {
    var useTestDatabase = false  // ❌ Test configuration in production
    
    private val database by lazy {
        if (useTestDatabase) {
            // test db
        } else {
            // real db
        }
    }
}
```

**Solution:** Create a separate test container or use parameterized containers.

```kotlin
class AppContainer(
    private val application: Application,
    private val isTest: Boolean = false  // Flag, not exposed publicly
) {
    // Use isTest internally only
}
```

Or better: Don't expose container details in tests at all—test at the integration level with mock dependencies injected.

---

### Pitfall 5: Not Using Lazy Initialization

**Problem:** Expensive operations (database, network setup) occur on app startup.

```kotlin
class AppContainer(app: Application) {
    // ❌ Retrofit initialized immediately
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://...")
        .build()
}
```

**Solution:** Always use `lazy` for expensive dependencies.

```kotlin
class AppContainer(app: Application) {
    // ✅ Retrofit initialized only on first access
    private val retrofit by lazy {
        Retrofit.Builder()
            .baseUrl("https://...")
            .build()
    }
}
```

---

## Progression: Service Locator → AppContainer → Hilt

As projects grow, the progression typically follows:

| Stage | Pattern | Approach | When to Move On |
|-------|---------|----------|-----------------|
| **Early** | Manual instantiation | Create all objects in Activity | Too many dependencies, hard to test |
| **Growing** | Service Locator | Central `ServiceLocator` class | Easier to manage, but hidden dependencies |
| **Mature** | AppContainer | Explicit dependency graph in organized container | Works well for medium apps |
| **Large/Enterprise** | Hilt / Dagger | Annotation-based, compile-time generation | Automatic dependency resolution, zero-runtime overhead |

---

# PART II: Dagger 2, Hilt, and Beyond

## Day 2: Automating Dependency Injection with Hilt

### The Evolution: Dagger 1 → Dagger 2 → Hilt

**Dagger 1** was the original dependency injection framework for Java/Android. It had limitations and poor error messages, making it difficult to use.

**Dagger 2** (by Square and the community) fixed these issues with:
- Better compile-time error detection
- Cleaner generated code
- Explicit dependency graphs
- Widely adopted across Android

**Hilt** (Google, 2021) is built on Dagger 2 but simplifies setup dramatically:
- Less boilerplate configuration
- Android-aware components out-of-the-box
- Better integration with Jetpack libraries
- Reduced annotation ceremony

**Key Insight:** Hilt auto-generates the boilerplate code we manually wrote with `AppContainer`, using annotations instead. It's Dagger 2 with smart defaults for Android.

### Why Annotation Processing?

All three frameworks use **annotation processing** at compile-time:

```
You write code with annotations
           ↓
Annotation processor reads annotations
           ↓
Generates dependency graph code
           ↓
Generated code injected into your classes
           ↓
At runtime, everything is wired up
```

**Advantage:** Errors caught at compile-time, not at runtime. If dependencies can't be resolved, the build fails immediately.

---

## Setting Up Hilt: Gradle Dependencies

### 1. Project-Level Build File (`build.gradle.kts`)

```kotlin
// Top-level build file
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.ksp) apply false  // KSP: Kotlin Symbol Processing
    alias(libs.plugins.kotlin.compose) apply false
    id("com.google.dagger.hilt.android") version "2.51.1" apply false
}
```

**What is KSP?** Kotlin Symbol Processing is faster and more reliable than KAPT (Kotlin Annotation Processing Tool). Use it when available.

### 2. Module-Level Build File — Plugins (`app/build.gradle.kts`)

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    id("com.google.dagger.hilt.android")
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.architecturestartercode"
    // ... rest of config
}
```

### 3. Module-Level Build File — Dependencies (`app/build.gradle.kts`)

```kotlin
dependencies {
    // Hilt core library
    implementation("com.google.dagger:hilt-android:2.51.1")
    
    // Hilt annotation processor (generates code at compile-time)
    ksp("com.google.dagger:hilt-android-compiler:2.51.1")
    
    // Hilt integration with Jetpack Navigation and Compose
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
    
    // Other existing dependencies...
    implementation("androidx.compose.runtime:runtime-livedata:$compose_version")
}
```

**Key Point:** The `ksp()` configuration applies the annotation processor that generates the dependency graph.

---

## Hilt Core Concepts

### The Hilt Application Class

Replace your manual `AppContainer` setup with a single annotation:

```kotlin
import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp  // ← This annotation tells Hilt to generate Application-level dependencies
class MoviesApplication : Application() {
    // That's it! No manual ServiceLocator or AppContainer needed.
}
```

**Register in AndroidManifest.xml:**

```xml
<application
    android:name=".MoviesApplication"
    android:icon="@mipmap/ic_launcher"
    ...>
    <!-- Activities and other components -->
</application>
```

### Supported Android Classes for Injection

| Android Class | Annotation | Use Case |
|---------------|-----------|----------|
| Application | `@HiltAndroidApp` | App-level initialization |
| ViewModel | `@HiltViewModel` | ViewModels with automatic factory |
| Activity | `@AndroidEntryPoint` | Activities (entry point for DI) |
| Fragment | `@AndroidEntryPoint` | Fragments |
| Service | `@AndroidEntryPoint` | Background services |
| Broadcast Receiver | `@AndroidEntryPoint` | BroadcastReceivers |
| View | `@AndroidEntryPoint` | Custom views |

---

## Basic Hilt Setup: @Inject on Constructors

### Step 1: Mark the ViewModel

```kotlin
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel  // ← Hilt will auto-generate a factory for this
class AllMoviesViewModel @Inject constructor(
    val moviesRepository: IMoviesRepository,
    // Other dependencies here
) : ViewModel() {
    // Your ViewModel logic
}
```

### Step 2: Mark the Activity

```kotlin
import androidx.appcompat.app.AppCompatActivity
import dagger.hilt.android.AndroidEntryPoint
import androidx.lifecycle.viewmodel.compose.viewModel

@AndroidEntryPoint  // ← Entry point for dependency injection in this Activity
class AllMoviesActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            // Hilt automatically provides the ViewModel
            val viewModel = viewModel<AllMoviesViewModel>()
            AllMoviesScreen(viewModel)
        }
    }
}
```

**⚠️ Common Mistake:** Forgetting `@AndroidEntryPoint` on the Activity. The Activity won't be able to access injected dependencies without it.

### Step 3: Mark Data Sources

```kotlin
class MoviesRemoteDataSource @Inject constructor(
    private val moviesService: MoviesService
) {
    suspend fun getAllMovies(): Result<List<Movie>> {
        val response = moviesService.getMovies()
        if (response.isSuccessful) {
            val movies = response.body()?.results ?: emptyList()
            return Result.success(movies)
        } else {
            val e = Exception("Failed to fetch movies: ${response.code()}")
            return Result.failure(e)
        }
    }
}

class MoviesLocalDataSource @Inject constructor(
    private val moviesDao: MoviesDao
) {
    suspend fun insertMovie(movie: Movie) {
        moviesDao.insertMovies(movie)
    }

    suspend fun deleteMovie(movie: Movie) {
        moviesDao.deleteMovies(movie)
    }

    fun getAllMovies(): LiveData<List<Movie>> {
        return moviesDao.getAllMovies()
    }
}
```

### Step 4: Mark the Repository

```kotlin
class MoviesRepository @Inject constructor(
    private val remoteDataSource: MoviesRemoteDataSource,
    private val localDataSource: MoviesLocalDataSource
) {
    suspend fun getAllMovies(): Result<List<Movie>> {
        return remoteDataSource.getAllMovies()
    }

    suspend fun insertMovieToFav(movie: Movie) {
        localDataSource.insertMovie(movie)
    }

    suspend fun deleteMovieFromFav(movie: Movie) {
        localDataSource.deleteMovie(movie)
    }

    fun getAllFavMovies(): LiveData<List<Movie>> {
        return localDataSource.getAllMovies()
    }
}
```

**Result:** Hilt sees the `@Inject` constructors and automatically generates the dependency graph. No factories, no manual wiring.

---

## Hilt Modules: Providing Complex Dependencies

When you can't simply inject with `@Inject constructor` (e.g., you need to configure Retrofit), use **Hilt Modules**.

### DataModule: Providing Retrofit and Room

```kotlin
import javax.inject.Singleton
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import androidx.room.Room
import com.example.architecturestartercode.data.db.AppDatabase
import com.example.architecturestartercode.data.movie.datasource.remote.MoviesService

@Module
@InstallIn(SingletonComponent::class)  // ← Scope: Application lifetime
object DataModule {

    @Provides
    @Singleton  // ← Single instance across the entire app
    fun provideRetrofit(): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://api.themoviedb.org/3/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    fun provideMoviesService(retrofit: Retrofit): MoviesService {
        // Hilt automatically passes the Retrofit instance we provided above
        return retrofit.create(MoviesService::class.java)
    }

    @Provides
    @Singleton
    fun provideMoviesDatabase(application: Application): AppDatabase {
        return Room.databaseBuilder(
            context = application,
            klass = AppDatabase::class.java,
            name = "movies_db"
        ).build()
    }

    @Provides
    fun provideMoviesDao(db: AppDatabase) = db.moviesDao()
}
```

**How it works:**
1. Hilt sees `@Provides` functions and knows they provide certain types.
2. When it encounters `moviesRepository: IMoviesRepository`, it checks: "Do I have a `@Provides` function that returns `IMoviesRepository`?"
3. If yes, it calls that function and injects the result.

---

## Using Interfaces with @Binds

**Problem:** Hilt can only inject concrete classes directly. If you want to inject an interface, you need to tell Hilt which implementation to use.

### Solution: @Binds

```kotlin
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.example.architecturestartercode.data.movie.IMoviesRepository
import com.example.architecturestartercode.data.movie.MoviesRepositoryImp

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun provideRepository(
        repositoryImp: MoviesRepositoryImp
    ): IMoviesRepository
    // Translation: "When someone asks for IMoviesRepository, give them MoviesRepositoryImp"
}
```

### DataSourceModule with @Binds

```kotlin
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.example.architecturestartercode.data.movie.datasource.remote.IMoviesRemoteDataSource
import com.example.architecturestartercode.data.movie.datasource.remote.MoviesRemoteDataSource
import com.example.architecturestartercode.data.movie.datasource.local.IMoviesLocalDataSource
import com.example.architecturestartercode.data.movie.datasource.local.MoviesLocalDataSource

@Module
@InstallIn(SingletonComponent::class)
interface DataSourceModule {

    @Binds
    fun bindRemoteDataSource(
        remoteDataSource: MoviesRemoteDataSource
    ): IMoviesRemoteDataSource

    @Binds
    fun bindLocalDataSource(
        localDataSource: MoviesLocalDataSource
    ): IMoviesLocalDataSource
}
```

**Key Difference:**
- `@Provides`: Use when you need to construct the object (Retrofit setup, database initialization).
- `@Binds`: Use for simple mappings from interface to implementation.

---

## Handling Multiple Implementations: Qualifiers

**Problem:** What if you have multiple implementations of the same interface? Or multiple instances of the same type?

Example: You want three different `CoroutineDispatcher` instances (IO, Default, Main).

### Solution: Custom Qualifiers

```kotlin
import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class IoDispatcher

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class DefaultDispatcher

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class MainDispatcher
```

### DispatcherModule: Providing Multiple Dispatchers

```kotlin
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

@Module
@InstallIn(SingletonComponent::class)
object DispatcherModule {

    @Provides
    @IoDispatcher
    fun provideIODispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @DefaultDispatcher
    fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @MainDispatcher
    fun provideMainDispatcher(): CoroutineDispatcher = Dispatchers.Main
}
```

### Using Qualifiers in ViewModels

```kotlin
@HiltViewModel
class AllMoviesViewModel @Inject constructor(
    val moviesRepository: IMoviesRepository,
    @DefaultDispatcher val defaultDispatcher: CoroutineDispatcher,
    @IoDispatcher val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    // Now you can use defaultDispatcher and ioDispatcher separately
    
    private val viewModelScope = viewModelScope + defaultDispatcher
}
```

**📌 Interview Question:** *"How does Hilt differentiate between multiple implementations of the same type?"*

**Answer:** *"Using custom qualifiers. You create an annotation with `@Qualifier`, and when providing or injecting, you use the same qualifier to mark the specific implementation you want. Hilt matches the qualifier at compile-time."*

---

## Hilt Components and Scopes

Hilt has **components** (containers) for different lifetimes in Android apps:

| **Hilt Component** | **Scope Annotation** | **Lifetime** | **Created For** |
|-------------------|-------------------|------------|-----------------|
| `SingletonComponent` | `@Singleton` | Entire app | Application |
| `ActivityRetainedComponent` | `@ActivityRetainedScoped` | Activity recreation (survives config changes) | Activity |
| `ViewModelComponent` | `@ViewModelScoped` | ViewModel lifetime | ViewModel |
| `ActivityComponent` | `@ActivityScoped` | Activity lifecycle | Activity |
| `FragmentComponent` | `@FragmentScoped` | Fragment lifecycle | Fragment |
| `ViewComponent` | `@ViewScoped` | View lifecycle | Custom View |
| `ServiceComponent` | `@ServiceScoped` | Service lifecycle | Service |

**Usage:**

```kotlin
@Module
@InstallIn(ActivityComponent::class)  // ← Activity-scoped
object ActivityModule {

    @Provides
    @ActivityScoped
    fun provideLogger(): Logger {
        return Logger()  // New instance per Activity
    }
}
```

**Key Insight:** Scope determines **when** the instance is created and **when** it's destroyed. Use the narrowest scope necessary.

---

## Field Injection in Activities (Legacy Pattern)

For classes instantiated by the system (Activity, Fragment), you can also use field injection:

```kotlin
@AndroidEntryPoint
class MyActivity : AppCompatActivity() {

    @Inject
    lateinit var logger: Logger  // Injected after onCreate()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logger.log("Activity created")  // logger is already set
    }
}
```

**⚠️ Important Note:** Field injection in Activities is convenient but creates mutable state. Prefer constructor injection in ViewModels, which is cleaner and testable.

---

## Generated Code Example

Hilt generates code behind the scenes. Here's a simplified example of what it produces:

```kotlin
// ← AUTO-GENERATED by Hilt (you don't write this)
public class AllMoviesViewModel_Factory implements Factory<AllMoviesViewModel> {
    
    @Override
    public AllMoviesViewModel get() {
        // Hilt recursively resolves dependencies
        IMoviesRepository repo = moviesRepositoryProvider.get();
        CoroutineDispatcher defaultDisp = defaultDispatcherProvider.get();
        
        return new AllMoviesViewModel(repo, defaultDisp);
    }
}
```

**Why this matters:** Hilt automates creating these factory methods. Without Hilt, you'd manually create them (as we did with `AllMoviesViewModelFactory` earlier).

---

## Alternative: Koin (Runtime Dependency Injection)

**Hilt** uses compile-time annotation processing (generates code at build time).

**Koin** is a Kotlin-focused DI library that resolves dependencies at **runtime** (no code generation).

### Comparison: Hilt vs. Koin

| Feature | Hilt | Koin |
|---------|------|------|
| **Code Generation** | Compile-time (safe, explicit) | Runtime (flexible, dynamic) |
| **Performance** | Zero overhead (generated code) | Small runtime cost (reflection-based) |
| **Learning Curve** | Steeper (annotations, modules) | Gentler (DSL-based configuration) |
| **Android Integration** | Native (Google-endorsed) | Good (Kotlin-first) |
| **Error Messages** | Clear compile-time errors | Runtime errors possible |
| **Best For** | Large apps, strict type safety | Rapid prototyping, Kotlin-only projects |

### Basic Koin Setup

#### 1. Add Dependency

```kotlin
dependencies {
    implementation("io.insert-koin:koin-android:3.5.0")
}
```

#### 2. Define Modules

```kotlin
import com.example.architecturestartercode.data.db.AppDatabase
import com.example.architecturestartercode.data.movie.MoviesRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

val dataModule = module {
    
    // Kotlin DSL: single creates a singleton
    single<Retrofit> {
        Retrofit.Builder()
            .baseUrl("https://api.themoviedb.org/3/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    single<AppDatabase> {
        Room.databaseBuilder(
            context = androidContext(),
            klass = AppDatabase::class.java,
            name = "movies_db"
        ).build()
    }

    single {
        val retrofit = get<Retrofit>()  // Get Retrofit from container
        retrofit.create(MoviesService::class.java)
    }

    // factory creates a new instance each time
    factory<MoviesRemoteDataSource> {
        MoviesRemoteDataSource(get())
    }
}

val repositoryModule = module {
    single<IMoviesRepository> {
        MoviesRepository(
            get<MoviesRemoteDataSource>(),
            get<MoviesLocalDataSource>()
        )
    }
}
```

#### 3. Initialize in Application Class

```kotlin
import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class MoviesApplication : Application() {
    
    override fun onCreate() {
        super.onCreate()
        
        startKoin {
            androidContext(this@MoviesApplication)
            modules(dataModule, repositoryModule)
        }
    }
}
```

#### 4. Inject in ViewModel (No annotations needed!)

```kotlin
import org.koin.androidx.viewmodel.ext.android.viewModel

class AllMoviesActivity : AppCompatActivity() {
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            // Koin automatically provides the ViewModel with dependencies
            val viewModel: AllMoviesViewModel by viewModel()
            AllMoviesScreen(viewModel)
        }
    }
}
```

**Key Difference:** Koin uses a DSL (Kotlin-style configuration) instead of annotations. Less ceremony, but runtime resolution.

---

## Handling Multiple Implementations in Koin

```kotlin
val repositoryModule = module {
    
    single<IMoviesRemoteDataSource> {
        MoviesRemoteDataSource(get())  // Bind interface to implementation
    }
    
    single<IMoviesLocalDataSource> {
        MoviesLocalDataSource(get())
    }
}
```

No qualifiers needed in Koin—just bind interfaces to implementations directly.

---

## Interview Questions & Answers

### 📌 Q1: What's the difference between Dagger and Hilt?

**Answer:** *"Dagger is a powerful, general-purpose DI framework with a steep learning curve due to boilerplate configuration. Hilt is built on Dagger but simplifies it specifically for Android. Hilt auto-generates the boilerplate, reducing annotation ceremony. Hilt is recommended for modern Android development."*

---

### 📌 Q2: What does `@HiltAndroidApp` do?

**Answer:** *"`@HiltAndroidApp` marks the Application class and triggers Hilt to generate the application-level component. It sets up the dependency graph root and enables injection in all Activities, Fragments, Services, etc. Forgetting this annotation means Hilt doesn't initialize, and `@AndroidEntryPoint` won't work."*

---

### 📌 Q3: Why do we need `@AndroidEntryPoint` on Activities?

**Answer:** *"`@AndroidEntryPoint` marks a class as an injection site. It tells Hilt to generate code that allows dependencies to be injected into that Activity/Fragment/Service. Without it, the system can't resolve dependencies, and you'll get errors at runtime."*

---

### 📌 Q4: When do you use `@Provides` vs. `@Binds`?

**Answer:** *"`@Provides` is used when you need logic to construct the object (configuration, initialization). `@Binds` is a lightweight alternative for simple mappings from an interface to its implementation. Use `@Binds` when possible because it generates less code."*

---

### 📌 Q5: What's the purpose of a qualifier?

**Answer:** *"Qualifiers differentiate between multiple implementations of the same type. For example, if you have three `CoroutineDispatcher` instances (IO, Default, Main), qualifiers tell Hilt which one to inject in each location. You define a custom qualifier annotation and use it on both the provider and the injection site."*

---

### 📌 Q6: Hilt vs. Koin—which should I use?

**Answer:** *"Hilt for large, type-safe production apps backed by Google. Koin for rapid prototyping or Kotlin-only projects where runtime flexibility matters. Hilt catches errors at compile-time; Koin catches them at runtime. Modern Android projects should use Hilt."*

---

### 📌 Q7: Can Hilt and Koin work together?

**Answer:** *"Generally, no. Each provides its own dependency resolution mechanism. Mixing them creates confusion and duplicate singletons. Pick one and stick with it."*

---

### 📌 Q8: What's annotation processing?

**Answer:** *"Annotation processing is a compile-time mechanism that reads annotations in your code and generates new code. For Hilt, the annotation processor reads `@Inject`, `@Module`, `@Provides`, etc., and generates the dependency graph and factory classes. Errors are caught at compile-time, not runtime."*

---

### 📌 Q9: What happens if I have multiple implementations of an interface without using qualifiers?

**Answer:** *"Hilt will throw a `DuplicateBindingException` at compile-time. It doesn't know which implementation to inject. You must use custom qualifiers to disambiguate. Example: `@IoDispatcher` and `@DefaultDispatcher` to distinguish between multiple `CoroutineDispatcher` instances."*

---

### 📌 Q10: How does Hilt auto-generate ViewModelFactory?

**Answer:** *"When you mark a ViewModel with `@HiltViewModel`, Hilt generates a factory that knows how to create that ViewModel with all its constructor dependencies. You don't need to manually implement `ViewModelProvider.Factory` anymore. Just use `viewModel<YourViewModel>()` in Jetpack Compose or Compose Navigation, and Hilt handles the rest."*

---

## Important Notes & Common Pitfalls

### 🚨 Pitfall 1: Forgetting `@HiltAndroidApp`

**Problem:**
```kotlin
class MoviesApplication : Application() {
    // Missing @HiltAndroidApp
}
```

**Error:** `@AndroidEntryPoint` in Activities fails silently or crashes at runtime.

**Solution:**
```kotlin
@HiltAndroidApp
class MoviesApplication : Application() {
    // Hilt is now initialized
}
```

---

### 🚨 Pitfall 2: Forgetting `@AndroidEntryPoint`

**Problem:**
```kotlin
class AllMoviesActivity : AppCompatActivity() {
    // Missing @AndroidEntryPoint
    val viewModel: AllMoviesViewModel by viewModel()  // ← Crash
}
```

**Error:** `IllegalStateException: Cannot access ViewModel before onCreate()`

**Solution:**
```kotlin
@AndroidEntryPoint
class AllMoviesActivity : AppCompatActivity() {
    val viewModel: AllMoviesViewModel by viewModel()  // Now works
}
```

---

### 🚨 Pitfall 3: Circular Dependencies

**Problem:**
```kotlin
@Module
object MyModule {
    @Provides
    fun provideA(b: B): A = A(b)
    
    @Provides
    fun provideB(a: A): B = B(a)  // A depends on B, B depends on A
}
```

**Error:** Stack overflow at runtime (infinite loop during dependency resolution).

**Solution:** Refactor to break the cycle with an abstraction:
```kotlin
interface Dependency
class A(dep: Dependency)
class B(dep: Dependency)
```

---

### 🚨 Pitfall 4: Multiple Implementations Without Qualifiers

**Problem:**
```kotlin
@Module
object DispatcherModule {
    @Provides
    fun provideDispatcher1(): CoroutineDispatcher = Dispatchers.IO
    
    @Provides
    fun provideDispatcher2(): CoroutineDispatcher = Dispatchers.Default
    // Hilt doesn't know which one to inject
}
```

**Error:** `DuplicateBindingException: CoroutineDispatcher is bound multiple times`

**Solution:** Use qualifiers:
```kotlin
@Provides
@IoDispatcher
fun provideDispatcher1(): CoroutineDispatcher = Dispatchers.IO

@Provides
@DefaultDispatcher
fun provideDispatcher2(): CoroutineDispatcher = Dispatchers.Default
```

---

### 🚨 Pitfall 5: Scope Mismatch

**Problem:**
```kotlin
@Module
@InstallIn(ActivityComponent::class)
object ActivityModule {
    @Provides
    @Singleton  // ← Singleton scope in Activity component (conflicting)
    fun provideLogger(): Logger = Logger()
}
```

**Error:** Scope mismatch. `@Singleton` requires `SingletonComponent`, not `ActivityComponent`.

**Solution:** Match scope to component:
```kotlin
@Module
@InstallIn(ActivityComponent::class)
object ActivityModule {
    @Provides
    @ActivityScoped
    fun provideLogger(): Logger = Logger()
}
```

---

### 📝 Important: Public Constructors & Modules

For `@Inject` constructor injection to work, the constructor must be **public**:

```kotlin
// ❌ WRONG: Private constructor
class MyRepository private constructor(val service: MyService) { }

// ✅ CORRECT: Public constructor
class MyRepository @Inject constructor(val service: MyService) { }
```

---

### 📝 Important: When Using Interfaces, Use @Binds

When you have an interface with an implementation, **always use `@Binds`** instead of `@Provides`:

```kotlin
// ❌ LESS EFFICIENT: Using @Provides for interface binding
@Provides
fun provideRepository(impl: MoviesRepositoryImp): IMoviesRepository {
    return impl
}

// ✅ PREFERRED: Using @Binds (generates less code)
@Binds
abstract fun provideRepository(impl: MoviesRepositoryImp): IMoviesRepository
```

`@Binds` is more efficient because it generates a lightweight adapter instead of a full factory method.

---

### 📝 Important: Annotation Processor Configuration

Make sure your build is using KSP (Kotlin Symbol Processing), not the older KAPT:

```kotlin
// ✅ CORRECT (Modern)
ksp("com.google.dagger:hilt-android-compiler:2.51.1")

// ❌ OUTDATED (Slower)
kapt("com.google.dagger:hilt-android-compiler:2.51.1")
```

KSP is faster and more reliable.

---

### 📝 Important: Testing with Hilt

For unit tests, you don't need Hilt. For integration/UI tests, use Hilt's test API:

```kotlin
@HiltAndroidTest
class AllMoviesActivityTest {
    
    @get:Rule
    val hiltRule = HiltAndroidRule(this)
    
    @Before
    fun setup() {
        hiltRule.inject()
    }
    
    @Test
    fun testMovieDisplay() {
        // Your test here
    }
}
```

This ensures Hilt injects dependencies for your tests.

---

## Summary: Hilt Best Practices

1. **Always use `@HiltAndroidApp`** on your Application class.
2. **Always use `@AndroidEntryPoint`** on Activities, Fragments, Services, etc.
3. **Use constructor injection** whenever possible (in ViewModels, repositories, data sources).
4. **Use `@Provides`** for complex object creation (Retrofit, Room).
5. **Use `@Binds`** for simple interface-to-implementation mappings.
6. **Use qualifiers** when you have multiple implementations of the same type.
7. **Match scopes to components** (`@Singleton` with `SingletonComponent`, etc.).
8. **Prefer Hilt over Koin** for new production Android apps.
9. **Use KSP, not KAPT** for annotation processing.
10. **Generate code and review it** to understand what Hilt creates behind the scenes.

---

## Key Concepts to Research

| Concept | Why It Matters | Where to Learn |
|---------|----------------|-----------------|
| **SOLID Principles** | DI implements Single Responsibility, Dependency Inversion. Understand why these matter. | Uncle Bob's "Clean Architecture" book, SOLID papers |
| **Inversion of Control (IoC)** | DI is one form of IoC. Learn the broader pattern. | "Inversion of Control Containers and the Dependency Injection pattern" by Martin Fowler |
| **Hilt (Google's DI Framework)** | Modern, recommended approach for Android. Builds on Dagger. | Google's official Hilt documentation, Android docs |
| **Dagger 2** | Industry-standard DI library. Compile-time code generation. | Dagger 2 documentation, Square's guides |
| **Mock Objects & Testing** | Use with `mockk()`, `Mockito`, or manual test doubles. | "Growing Object-Oriented Software, Guided by Tests" (Freeman & Pryce) |
| **Service Locator Anti-Pattern** | Why it's controversial. Understand the tradeoffs. | Martin Fowler's article "Service Locator is an Anti-Pattern" |
| **Factory Pattern** | Often paired with DI. Understand when to use factories. | Gang of Four design patterns book |
| **Lazy Initialization** | Memory optimization technique. Know when it's appropriate. | Kotlin `lazy` documentation |
| **Repository Pattern** | Abstraction layer for data access. Works hand-in-hand with DI. | Google Architecture guide on Repository pattern |

---

## Summary

**Dependency Injection is the cornerstone of modern, testable Android architecture.**

1. **Start Simple:** Use constructor injection; make dependencies explicit.
2. **Organize:** As your app grows, use an `AppContainer` to centralize dependency creation.
3. **Test Early:** Pass mock dependencies to classes for isolated testing.
4. **Scale Up:** When managing becomes complex, graduate to **Hilt** for automatic dependency resolution.

The shift from "class creates its own dependencies" to "dependencies are injected" is a paradigm shift that pays dividends in code clarity, testability, and maintainability for years to come.

---

## Additional Resources

- **Google Android Architecture Guide:** https://developer.android.com/guide/architecture
- **Hilt Official Documentation:** https://developer.android.com/training/dependency-injection/hilt-android
- **Martin Fowler on Dependency Injection:** https://martinfowler.com/articles/injection.html
- **Kotlin `by lazy` Documentation:** https://kotlinlang.org/docs/delegated-properties.html#lazy
