### Project Roadmap & Branches
This project is divided into four distinct branches, each representing a different stage of Dependency Injection evolution:

- `manual-di` branch
The foundation of DI. Dependencies are managed manually using a custom AppContainer class to share objects across the application.

- `di` branch
Implementation of a custom Service Locator to manage and provide dependencies, reducing boilerplate compared to the pure container approach.

- `koin` branch
Migrating to Koin, using a pure Kotlin DSL for a lightweight, developer-friendly injection process without code generation.

- `hilt` branch
The industry standard. Implementing Hilt to leverage Dagger's power with Android-specific wrappers and compile-time validation.
