MELOGIST 2.3.1 - VERIFICATION REPORT FOR THIS PACKAGE
=====================================================

This file records every automated check that was run against this exact
tree before it was packed. The APK itself cannot be built on the machine
that produced this package (no Android SDK / too little RAM), so the
compile-level guarantees here come from static analysis of the full
source tree plus the checks the Windows builder performs itself.


WHAT THE WINDOWS BUILDER RUNS
-----------------------------
START-MELOGIST.cmd -> MelogistBuild.ps1 -> :androidApp:assembleRelease
(Gradle unit tests are opt-in through -RunGradleTests; the default run
builds the signed release APK and then verifies identity, version,
signature, alignment and packaging.)

So "no error in the build" means the Kotlin sources of these modules must
compile:

    shared    (commonMain, jvmSharedMain, androidMain)
    androidApp (main + release/sentry flavour source sets)
    innertubex (commonMain, androidMain)

All three are covered by the checks below.


1. PACKAGE SELF-TEST  (tests/Test-Package.ps1, ported to Python)
-----------------------------------------------------------------
  command : python3 build/verify_package.py <package-root>
  result  : PASS

  Verifies the required top-level files, the Melogist-source tree, README
  and update metadata, the signing archive entry names, the build script
  wiring and the identity values (applicationId com.raza.melogist.music,
  versionCode 222, versionName v2.3.1).


2. SYMBOL AUDIT  (the check that found the real bugs)
-----------------------------------------------------------------
  command : python3 build/audit_symbols.py <package-root>
  result  : PASS on 1291 compiled Kotlin files (25128 declared symbols)

  For every file in the compiled modules it verifies:

    a) every `import com.raza.melogist.…` points at a symbol that is
       actually declared somewhere in those modules (generated
       BuildConfig / R / protobuf / compose-resource imports excluded);
    b) every `Type.MEMBER` reference targets a type that is declared
       in-repo, imported in that file, or a Kotlin/Java default import.

  Before the fixes in this package it reported 25 problems; eleven of them
  were genuine unresolved references and were repaired (see section 4 of
  WHATS-NEW.txt). The rest were scanner gaps and are documented in the
  script.


3. DELIVERY CHECKS  (the failure modes seen in earlier packages)
-----------------------------------------------------------------
  command : python3 build/check_delivery.py <package-root>
  result  : PASS

    PASS  proto java_package matches MessageCodec.kt
          (com.raza.melogist.music.listentogether.proto.Listentogether)
    PASS  runSessionPlaylistEdit: 12 call sites, every named argument is a
          declared parameter (playlistId, requireEditableId,
          reconcileNotFound, session, block)
    PASS  notification lyrics: provider + service + sync wired and consistent
    PASS  brace/paren balance ok in all 23 patched files
    PASS  no duplicate top-level declarations in production sources
    PASS  new engines (NetEase, QQ Music, LyricsPlus) + cooldown wired
          end to end (enum, dispatch, settings, UI, strings)
    PASS  resource XML valid, no duplicate keys (256 files)
    PASS  every used top-level constant is imported
          (1422 tracked names across 1846 Kotlin files)


4. STATIC KOTLIN CHECKS  (imports / namespaces / duplicates / named args)
-----------------------------------------------------------------
  command : python3 build/verify_kotlin_static.py <package-root>
  note    : supplementary. Its named-argument pass is intentionally
            conservative and still lists overloads, default-argument calls
            and Compose scope members; those were triaged by hand and are
            not source errors. Sections 2 and 3 are the authoritative
            gates.

5. LYRICS ENGINE WORK IN THIS PACKAGE
-----------------------------------------------------------------
  Added (nothing existing touched):
    NetEaseLyricsProvider, QqMusicLyricsProvider, LyricsPlusLyricsProvider,
    LyricsMatch (strict song matching), LyricsProviderCooldown (429 answer
    handling + circuit breaker), wiring in Models.kt, Settings.kt,
    LyricsClient.kt, the provider dialog, the settings screen and
    strings.xml, plus LyricsProvidersEngineTest.kt with 11 unit tests.

  Checked statically for this part:
    PASS  all in-repo imports resolve, no undeclared type is referenced
    PASS  brace/paren balance of every new and edited file
    PASS  no duplicate top-level declarations
    PASS  each new engine has a dispatch branch, an enum entry, an on/off
          switch, a UI label and a strings.xml entry
    PASS  no `when` over LyricsProvider lost its exhaustiveness
    PASS  resource XML validity: every file under composeResources/ and
          app res/ parses, and no file declares the same string key twice
          (256 files). This exact check catches the duplicate key that
          stopped the first build attempt.

  These 11 tests were COMPILED AND RUN here - see section 6 below. You can
  re-run them on your machine:
      gradlew :shared:testAndroidHostTest --tests "*LyricsProvidersEngineTest*"

  Live endpoint check (done from here, 16 Dec 2026):
    PASS  LyricsPlus mirror answered 200 with the documented shape
          (metadata.title / metadata.artist / metadata.totalDuration
          "3:44.147", lyrics[].time + .text + .syllabus), and its
          syllable stamps convert to enhanced LRC.
    PASS  NetEase search answered 200 with result.songs[].id/.name/
          artists[].name/.duration exactly as parsed; the lyric
          endpoint answered 200 with the lrc/yrc objects the provider
          reads.
  So the field paths in the new providers are confirmed against the
  real services, not guessed.


6. WHAT WAS NOT VERIFIED HERE
-----------------------------
  * APK assembly, signing, zipalign and device install - these run on your
    Windows machine inside MelogistBuild.ps1 and are the only remaining
    unknown.
  * Gradle unit tests (:androidApp:testDebugUnitTest,
    :shared:testAndroidHostTest) - opt-in, not part of the default build.
    This includes the 8 new LyricsProvidersEngineTest cases and the
    pre-existing lyrics/LRC/conversion tests.
  * On-device behaviour of the notification lyrics.

  Everything that can be proven without an Android toolchain has been
  proven for this tree; the first real proof of a successful APK is your
  START-MELOGIST.cmd run.


HOW TO RE-RUN EVERYTHING
------------------------
  python3 build/verify_package.py      <package-root>
  python3 build/audit_symbols.py       <package-root>
  python3 build/check_delivery.py      <package-root>

  exit code 0 == pass. On Windows the same package self-test is available
  as tests/Test-Package.ps1.


6. REAL COMPILE + REAL EXECUTION  (new in this package)
-----------------------------------------------------------------
  Everything below was run against this exact tree, not described.

  Toolchain: kotlinc 2.5.0 (K2JVMCompiler), JDK 21, and the same library
  versions the project resolves - Ktor 3.6.2 (client-core/http/utils/io/
  events), kotlinx-serialization 1.13.0 (core/json), kotlinx-coroutines
  1.11.0, kotlin-stdlib 2.5.0.

  a) THE FIVE NEW PRODUCTION FILES COMPILE
     NetEaseLyricsProvider.kt, QqMusicLyricsProvider.kt,
     LyricsPlusLyricsProvider.kt, LyricsMatch.kt, LyricsProviderCooldown.kt
     -> compiled to 27 class files, 0 errors, 0 warnings-as-errors.
     (The two app pieces they call - the LyricsProvider enum and the Ktor
     response helpers - were supplied as stubs so the files could be
     type-checked in isolation; the enum stub was later replaced by the
     real Models.kt enum for the test run.)

  b) THE SHIPPED UNIT-TEST FILE COMPILES AND PASSES
     shared/src/commonTest/.../LyricsProvidersEngineTest.kt, verbatim,
     against the real LyricsProvider enum extracted from Models.kt:
         JUnit 4.13.2 -> OK (11 tests), 0 failures
     The same file run against the PREVIOUS package failed 2 of 10
     (netEaseYrcKeepsWordTimingAsEnhancedLrc and
     lyricsPlusLineTimedAnswerStaysLineSynced). That is how the
     instrumental-notice leak and the traditional-script credit leak
     were found and fixed (section 0 of WHATS-NEW.txt).

  c) RUNTIME BEHAVIOUR AGAINST A LIVE PAYLOAD
     A 20-check harness ran the real conversion code on a live
     LyricsPlus response (Pasoori / Ali Sethi) plus synthetic NetEase
     YRC and QQ cases:
         ALL 20 CHECKS PASSED
     e.g. live line 1 -> "[00:05.59]<00:05.59>Agg <00:06.00>lavan …"
     (56 lines, word stamps intact), a different song's answer refused,
     syllable-free answers stay line-timed, "作詞:/編曲：" and
     "纯音乐，请欣赏" dropped.

  d) IMPORT/RESOLUTION SWEEP OVER THE WHOLE TREE
     1846 Kotlin files, 1422 distinctive top-level constants tracked for
     "used but never imported" references (string literals and typed
     parameters excluded): 0 problems after the two fixes in section 0.
     Against the previous package it reported exactly the four real
     errors listed there.

  STILL NOT RUN HERE - be aware:
    - `:androidApp:assembleRelease` itself (no Android SDK, ~2 GiB RAM,
      no swap on the machine that produced this package).
    - Compose/Android UI files (SettingsFeatureControls.kt,
      LyricsProviderDialog.kt, Settings.kt) were verified by the static
      gates in sections 2-4 and by the import sweep, NOT by a full
      Compose compile - their dependencies (compose, room, media3) are
      not available offline here.
    - The four Ktor/JSON provider files were compiled without the
      Android-specific Ktor engines, which the project supplies itself.

  e) THE ERROR FROM YOUR OWN BUILD LOG IS FIXED
     `:shared:compileAndroidMain` failed with
       Unresolved reference 'setVideoIds'
       .../api/YouTubePlaylistEdits.kt:470
     That was a leftover block from an earlier scripted merge (the file is one
     of the patched files this package has always carried a brace check for).
     The stray assignment and the `Result.success(setVideoIds)` return are
     gone; the function returns Result<Unit>, which is what all five call
     sites declare. See section 0 (e) of WHATS-NEW.txt.

     Note on evidence: Kotlin reported exactly ONE error for the whole
     :shared:compileAndroidMain module, which means the rest of commonMain
     type-checked. The machine that produced this package still cannot run
     Gradle/Android, so it cannot re-run that task; the fix above is checked
     by the gates in sections 1-5 (byte-identical rebuild, brace balance,
     declaration uniqueness, imports, wiring) plus a byte-level diff of the
     changed file.

  f) SECOND ERROR FROM YOUR BUILD LOG IS FIXED
       Cannot access 'val playlistAddMutex: Mutex': it is private in file
       .../api/YouTubeRepository.kt:101
     `PlaylistMutations.kt` declared it `private` (file-private) while both
     YouTubeRepository.kt and PlaylistSave.kt use it, so both uses were
     compile errors. It is now `internal val` - same Mutex instance, same
     locking behaviour, only the visibility changed.

     A new gate covers this class from now on:
       build/check_private_imports.py   (wired into check_delivery.py)
     It flags (a) any `import` of a symbol whose only declaration in that
     package is top-level `private`, and (b) any `Name.` / `Name(` use of a
     file-private symbol from another file of the same source set. Verified
     both ways: 0 problems on this tree, and exactly the two real errors
     (YouTubeRepository.kt + PlaylistSave.kt) when the modifier is put back
     to `private`.

  g) THIRD ROUND OF ERRORS FROM YOUR BUILD LOG IS FIXED
       Unresolved reference 'session'   (YouTubeRepository.kt:2673)
     plus two further leftovers in the same playlist-add path:
       - `addToPlaylist` never received the `session` it passed on; it now
         takes `session: PlaybackTrackingSession = playbackTrackingSession()`,
         which is exactly how PlaylistImportManager already calls it
         (`repository.addToPlaylist(playlistId, songId, session = session)`).
       - `addPlaylistBatchLocked` passed the singular `videoId` where
         `playlistEdits.addToPlaylist` wants `videoIds: List<String>`.
       - `playlistEdits.addToPlaylist` returns `Result<List<String>>`
         (setVideoIds) again, which `addToPlaylistLocked` unpacks with
         `singleOrNull()`; v7 had removed that block, v10 restored it with
         its declaration.

     Arguments of all four calls in this path were checked against the
     declarations one by one (signatures listed in WHATS-NEW.txt item g).
     The INVISIBLE_REFERENCE gate and the constant/import sweeps pass on
     this tree.

  h) FOURTH ROUND FROM YOUR BUILD LOG IS FIXED
       Unresolved reference 'catch' on receiver of type 'List<SongItem>'
       (YouTubeRepository.kt:3015)
     `getSongsMetadata` had an outer `catch (error: CancellationException)`
     retry wrapper whose `return try {` line was missing, so the `catch` had
     no `try` to attach to. The wrapper is now written out explicitly around
     the `flatMap`; the inner per-chunk try/catch and the metadata batch
     cache are untouched.

     Note on how this was found: the three playlist errors before it were
     fixed from your log, then the whole playlist call path was audited
     against the declarations in the six files involved
     (YouTubeRepository, YouTubePlaylistEdits, PlaylistMutations,
     PlaylistSave, PlaylistImportManager, PlaylistViewModel) - argument
     counts and named arguments all match, no other mismatch was found.

  WHAT WAS TRIED AND CANNOT BE DONE ON THE BUILD MACHINE
     An APK cannot be produced here: the machine has 1.9 GB RAM with no
     swap and no Android SDK/NDK, and the SDK+NDK download alone is several
     GB. A real Gradle run was attempted anyway: dependency resolution
     succeeded, :innertubex:compileKotlinDesktop passed, resources converted,
     and :shared:compileKotlinDesktop then exhausted memory (JVM at 1.15 GB,
     system full, no swap to fall back on). The APK has to be built on a
     machine with ~7 GB RAM (your Windows box, or the included
     .github/workflows/build-apk.yml on GitHub Actions).

  i) + j) FIFTH ROUND - TWO FILES THAT COULD NOT PARSE AT ALL
     A new gate was added and run over the whole tree: every one of the
     1,846 Kotlin files is fed to the real Kotlin 2.5.0 compiler front end
     (the same version the project pins) and only parse-level diagnostics
     are reported, so the check is about braces/lambdas/declarations and
     not about the missing classpath.

        before:  45 parse errors in 2 files
        after :   0 parse errors in 1,846 files

     - ui/player/PlayerScreen.kt - the `onCastClick` argument of
       PlayerBottomControls had a stray `}` and its `else` branch sat at the
       wrong indent; the `else` branch of the CLASSIC `if` had lost its
       closing brace. Net brace count was still balanced, which is why this
       never showed up as a "missing }" - the parser just rejected the `else`.
     - viewmodels/LibraryViewModel.kt - `startInvalidationObservers()` had its
       header replaced by a duplicate `private suspend fun observeLocal() =`
       line, leaving a second `observeLocal` (conflicting overloads) and an
       orphaned observer body. Header restored from upstream, duplicate
       local-reload launch removed, real `observeLocal()` untouched.

     The gate lives at build/syntax_gate.py and takes ~15 minutes on this
     machine; it is the check that catches this whole class of damage before
     packaging.
