# KTIJ-39840 — Gradle libraries imported without class roots

A fresh IntelliJ import registers project-level libraries with their
coordinates intact but **no class roots**, so every module referencing them
analyses without the jar. Gradle is unaffected: `./gradlew build` resolves the
same coordinates to real, existing jars and compiles.

Two plugins have to be present together, and **neither alone reproduces it**:

- at least one module applying `com.android.kotlin.multiplatform.library`
- at least one module applying `com.android.application`

## The two branches

Both branches contain the identical 13 module directories. They differ by one
line in `settings.gradle.kts`:

| branch  | `include(":app0", ":app1")` | expected |
|---------|-----------------------------|----------|
| `main`  | absent                      | every library has its jar |
| `repro` | present                     | the shared `-jvm` libraries have no roots |

Modules:

- `:shared` — Kotlin Multiplatform, `jvm()` plus an AGP-KMP `android { }` target, `ktor-client-core` in `commonMain`
- `:android0..3` — Kotlin Multiplatform with AGP-KMP Android targets, depending on `:shared`
- `:app0..1` — `com.android.application`
- `:server0..5` — plain Kotlin JVM, using `ktor-server-core` and `:shared`

## Reproducing it

**A fresh import is required.** Re-syncing a project that has already been
imported *heals* the roots, and repeated re-syncs also accumulate stale library
entries. Switching branch in an open window therefore shows nothing. Use two
separate clones, each opened exactly once:

```bash
git clone -b main  <url> ktij-39840-clean
git clone -b repro <url> ktij-39840-repro
```

Open each directory in IntelliJ, let the Gradle import finish, then **close the
window** — the model is flushed on close. Then, in each clone:

```bash
./tools/count-empty-roots.py
```

It counts `<library>` entries whose `<CLASSES>` has no `<root>` child in

```
~/Library/Caches/JetBrains/IntelliJIdea<ver>/projects/<dir>.<hash>/
    external_build_system/project/libraries.xml
```

Note that `libraries.xml` is rewritten only when the library *set* changes, so
its timestamp never proves a sync happened.

A broken entry looks like this:

```xml
<library name="Gradle: io.ktor:ktor-utils-jvm:3.4.2">
  <properties groupId="io.ktor" artifactId="ktor-utils-jvm" version="3.4.2" />
  <CLASSES />          <!-- no jar -->
  <JAVADOC />
  <SOURCES />
</library>
```

## What it looks like in the editor

The error names a supertype rather than anything in the source:

```
Cannot access 'io.ktor.util.pipeline.Pipeline' which is a supertype of
'io.ktor.server.application.Application'. Check your module classpath for
missing or conflicting dependencies.
```

The analyzer loads `Application` from `ktor-server-core-jvm`, which kept its
jar, then follows the supertype chain into `ktor-utils-jvm`, which did not.
`:server0..5` each contain an `Application.module()` that shows this.

## Mechanism

IntelliJ keys project-level libraries by a name derived from the coordinates
alone, and every module needing an artifact points at that one shared entry.
Two descriptions of the same coordinates are therefore not two libraries — they
compete to define one.

Under `com.android.kotlin.multiplatform.library`, KGP emits every `androidMain`
dependency twice, once as `KOTLIN_COMPILE` and once as `KOTLIN_RUNTIME`, with
identical coordinates. Measured with `resolveIdeDependencies` on the project
this was found in:

```
androidMain   30 coordinates,  30 emit both compile + runtime
jvmMain       36 coordinates,   0 emit both
```

Both entries carry a real, existing jar path, so nothing upstream is missing
the file — and the duplication on its own is harmless, since the `main` branch
here has it and imports cleanly. Only when a `com.android.application` module
is also present does the collapse of those duplicate entries yield a library
with no roots.

The remaining unknown is which side of that interaction drops the payload:
whether the merge of same-named entries is last-writer-wins with one writer
contributing a rootless placeholder, or whether the Android application import
path registers the coordinate expecting to supply the file itself and the
hand-off never happens.

## Ruled out

Each of these was tested and eliminated:

- Stale IDE caches — a clean re-import reproduces exactly
- The build itself — Gradle resolves every coordinate to a real jar
- Artifact transforms — outputs exist; most libraries resolve straight from `modules-2`
- `org.gradle.configuration-cache`
- The `LibraryDataService — Multiple project level libraries` warning, which fires in clean projects too
- Project scale, iOS/JS/wasm targets in the shared module, and the exact Kotlin/AGP patch versions

## Environment

IntelliJ IDEA 2026.2 (IU-262.9437.185) · AGP 9.1.1 · Kotlin 2.4.0 ·
Gradle 9.7.1 · JDK 25 · ktor 3.4.2 · compileSdk 37

## Workarounds

- **Exclude the `com.android.application` modules from the IDE project.** The
  `main` branch here is exactly that. It can be a property-gated `include` in
  `settings.gradle.kts`. The cost is that the Android apps cannot be built from
  that window.
- **Replace the Android-KMP library plugin** with `com.android.library` plus
  `androidTarget()`, which eliminates the duplicate emission — deprecated.
