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
11. [Key Concepts to Research](#key-concepts-to-research)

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

**This guide covers up to AppContainer.** For larger codebases, research **Hilt** (recommended for modern Android) or **Dagger** (powerful, steeper learning curve).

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
