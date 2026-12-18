# build-logic

Gradle convention plugins, in the style of
[Now in Android's build-logic](https://github.com/android/nowinandroid/tree/main/build-logic).
Owner: **A0 Architect**. Module build files apply these plugins instead of configuring Android,
Kotlin or lint themselves.

| Plugin id | Use it for | What it sets up |
| --- | --- | --- |
| `chalkmate.android.application` | `app` | AGP application, SDK levels, Java 17, desugaring, lint |
| `chalkmate.android.application.compose` | `app` | Compose compiler, BOM, tooling |
| `chalkmate.android.library` | Android `core:*` modules | AGP library, SDK levels, Java 17, desugaring, lint, JUnit Platform tests |
| `chalkmate.android.library.compose` | `core:designsystem`, `core:ui` | Library + Compose |
| `chalkmate.android.feature` | every `feature:*` | Library + Compose + Hilt + the only dependencies a feature may have |
| `chalkmate.jvm.library` | `core:model`, `core:domain`, `core:testing`, `contracts`, `architecture-tests` | Pure Kotlin/JVM, lint, JUnit Platform tests |
| `chalkmate.hilt` | modules that bind or inject | KSP + Hilt (Android or JVM) |
| `chalkmate.android.lint` | applied by the plugins above | Android Lint for Android and JVM modules |
| `chalkmate.android.room` | `core:data` | Room Gradle plugin (schema export), KSP, Room runtime and test helpers |
| `chalkmate.android.screenshot` | UI/feature modules with screenshot tests | Roborazzi, Robolectric, JUnit 4, Compose UI test and accessibility checks |
| `chalkmate.android.test` | `benchmarks`, `e2e` | `com.android.test`, SDK levels, Java 17, desugaring, lint, module graph check |
| `chalkmate.kotlin.serialization` | `core:model` and serialization modules | `org.jetbrains.kotlin.plugin.serialization` and `kotlinx-serialization-json` |

Shared values live in `com.chalkmate.buildlogic`: SDK levels in `ChalkmateSdk.kt`, Kotlin and test
setup in `KotlinAndroid.kt`, Compose setup in `AndroidCompose.kt`.

Rules:
- Kotlin warnings are errors everywhere, including in build-logic itself. AGP and Gradle
  deprecations therefore fail the build: fix them, don't suppress them.
- AGP 9 has built-in Kotlin. Never apply `org.jetbrains.kotlin.android`; configure the `kotlin {}`
  extension that AGP registers ([docs](https://developer.android.com/build/migrate-to-built-in-kotlin)).
- Versions come only from `gradle/libs.versions.toml`.
- Module build files apply only `chalkmate.*` plugins (ARCH-006 in `architecture-tests` checks it).
- build-logic gets ktlint and detekt too. The root `./gradlew check`, `ktlintCheck` and
  `ktlintFormat` also run them here, because task names on the command line don't reach into
  included builds.
