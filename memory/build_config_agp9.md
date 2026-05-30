---
name: build-config-agp9
description: Critical AGP 9.1.1 + Kotlin 2.2.10 build configuration for m-feishin project
metadata:
  type: project
---

## Working Gradle/Plugin Versions (AGP 9.1.1 + Kotlin 2.2.10)

- **AGP**: 9.1.1
- **Kotlin**: 2.2.10
- **KSP**: 2.3.8 (standalone versioning, NOT `2.2.10-2.0.2` format)
- **Hilt**: 2.59.1 (2.56.1 uses BaseExtension removed in AGP 9.x)
- **hilt-navigation-compose**: 1.3.0
- **Retrofit serialization converter**: `com.squareup.retrofit2:converter-kotlinx-serialization:2.11.0` (NOT jakewharton's library)

## Critical Plugin Setup for AGP 9.x

In AGP 9.x, `android.application` bundles Kotlin. Do NOT apply `org.jetbrains.kotlin.android` separately — it causes "Cannot add extension with name 'kotlin'" conflict.

app/build.gradle.kts plugins block:
```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)       // NOT kotlin.android!
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
}
```

No `kotlinOptions {}` block needed — `compileOptions {}` handles Java version targeting.

**Why:** AGP 9.x uses "built-in Kotlin" — the Android plugin handles Kotlin compilation natively. KSP 2.3.x is the new standalone version designed for this model.
