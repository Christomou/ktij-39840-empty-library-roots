# KTIJ-39840 — a Gradle library imported with no class roots

A fresh IntelliJ import registers a project-level library with its coordinates
intact but an empty `<CLASSES>` element. Every module referencing it then
analyses without the jar. Gradle is unaffected — `./gradlew build` resolves the
same coordinate to a real file.

Two plugins have to be present together, and neither alone does it:

- at least one module applying `com.android.kotlin.multiplatform.library`
- at least one module applying `com.android.application`

## Measured here

| branch  | `include(":app0", ":app1")` | libraries with no class roots |
|---------|-----------------------------|-------------------------------|
| `main`  | absent                      | **0 of 23**                   |
| `repro` | present                     | **1 of 23** — `org.jetbrains.kotlinx:kotlinx-coroutines-slf4j:1.10.2` |

Both numbers come from fresh imports of separate clones on IDEA 2026.2. The
branches are one line of `settings.gradle.kts` apart; the `app0/` and `app1/`
directories are identical on both.

## Scale in a real project

This project loses one library. The private multi-module project this was found
in loses **50**, including the entire `io.ktor:*-jvm` closure, which is what
makes it visible as `Unresolved reference 'util'` on
`io.ktor.util.logging.KtorSimpleLogger`, `Unresolved reference 'http'` on
`io.ktor.http.ContentType`, and

```
Cannot access 'io.ktor.util.pipeline.Pipeline' which is a supertype of
'io.ktor.server.application.Application'.
```

Each of those maps to a library with `"roots": []` in that project's
`projectStructure/Libraries.json`. Same defect, wider blast radius. The
attachments on the issue carry that file.

## Which library gets hit

In both projects the rootless library is one that a Kotlin Multiplatform
module's `androidMain` references while the **same module's `jvmMain` does
not**:

- here, `kotlinx-coroutines-slf4j` is the only library in the project with that
  profile, and it is the only one that loses its roots; every other library is
  referenced by `commonMain`, `jvmMain` and `androidMain` alike, and keeps its jar
- in the real project, `ktor-client-core-jvm` is referenced by one KMP module's
  `androidMain` but not by that module's `jvmMain`, while two sibling KMP
  modules reference it symmetrically

That asymmetry is the best predictor we found of which coordinate breaks.

## Reproducing it

**A fresh import is required.** Re-syncing an already-imported project *heals*
the roots, so switching branch in an open window shows nothing. Use two clones,
each opened exactly once:

```bash
git clone -b main  <url> ktij-39840-clean
git clone -b repro <url> ktij-39840-repro
```

Open each in IntelliJ, let the Gradle import finish, then **close the window** —
the model is flushed on close. Then, in each clone:

```bash
./tools/count-empty-roots.py
```

It counts `<library>` entries whose `<CLASSES>` has no `<root>` child in

```
~/Library/Caches/JetBrains/IntelliJIdea<ver>/projects/<dir>.<hash>/
    external_build_system/project/libraries.xml
```

`libraries.xml` is rewritten only when the library *set* changes, so its
timestamp never proves a sync happened. A broken entry looks like this:

```xml
<library name="Gradle: org.jetbrains.kotlinx:kotlinx-coroutines-slf4j:1.10.2">
  <properties groupId="org.jetbrains.kotlinx" artifactId="kotlinx-coroutines-slf4j" version="1.10.2" />
  <CLASSES />          <!-- no jar -->
  <JAVADOC />
  <SOURCES />
</library>
```

## Mechanism

IntelliJ keys project-level libraries by a name derived from the coordinates
alone, and every module needing an artifact points at that one shared entry.
Two descriptions of the same coordinates are therefore not two libraries — they
compete to define one.

Under `com.android.kotlin.multiplatform.library`, KGP emits every `androidMain`
dependency twice, once as `KOTLIN_COMPILE` and once as `KOTLIN_RUNTIME`, with
identical coordinates. Measured with `resolveIdeDependencies` on the real
project: `androidMain` 30 coordinates, all 30 emitting both; `jvmMain` 36
coordinates, none of them. Both entries carry a real jar path, and the
duplication alone is harmless — the `main` branch here has it and imports
cleanly. Only with a `com.android.application` module present does the collapse
of those duplicates yield a library with no roots.

The open question is which side drops the payload: whether the merge of
same-named entries is last-writer-wins with one writer contributing a rootless
placeholder, or whether the Android application import path registers the
coordinate expecting to supply the file itself and the hand-off never happens.

## Ruled out

- Stale IDE caches — a clean re-import reproduces exactly
- The build — Gradle resolves every coordinate to a real jar
- Artifact transforms — outputs exist; most libraries resolve straight from `modules-2`
- `org.gradle.configuration-cache`
- The `LibraryDataService — Multiple project level libraries` warning, which fires in clean projects too
- iOS/JS/wasm targets on the shared module, and the exact Kotlin/AGP patch versions

## Environment

IntelliJ IDEA 2026.2 (IU-262.9437.185) · AGP 9.1.1 · Kotlin 2.4.0 ·
Gradle 9.7.1 · JDK 25 · ktor 3.4.2 · compileSdk 37

## Workarounds

- **Keep the `com.android.application` modules out of the IDE project**, as the
  `main` branch does. It can be a property-gated `include`. The cost is that the
  Android apps cannot be built from that window.
- **Use `com.android.library` with `androidTarget()`** instead of the AGP-KMP
  library plugin, which removes the duplicate emission — deprecated.
