# Melogist — latest upstream additions

This is a source update of the existing Melogist app, not a clean replacement app.

## Scope

The existing Melogist source and identity are retained:

- application ID: `com.raza.melogist.music`
- namespace: `com.raza.melogist.android`
- version code: `222`
- version name: `v2.3.1`
- label: `Melogist`

Only new upstream updates/features from Metrolist `v14.1.0` through `29285c20afc250c1ffbea611167d779074faa51c` were added. Existing custom files were preserved during overlapping edits; upstream deletions were not used to remove existing Melogist files.

## Included upstream updates

The upstream v14.2.0 changelog includes Android Auto search/queue/car screens, library downloaded/liked filters and sorting, optional API/MCP control, AI song labels, crossfade, desktop player improvements, casting/Device Connect/widget updates, and playback/download/lyrics/Discord fixes. The exact source is included; see `Melogist-source/docs/changelog.md`.

InnerTubeX `e1909869d447f6bc8b570f61c03070e61ea974bc` is included with the completed-response late-token SABR retry fix and its regression test. The app uses the sibling `innertubex/` source by default through `useLocalInnerTubeX=true`.

## Layout

- `Melogist-source/`: existing Melogist app plus the new upstream changes and required submodules.
- `innertubex/`: latest InnerTubeX source plus the SABR fix.
- `patches/innertubex-sabr-fix.patch`: local library fix relative to `e1909869d447f6bc8b570f61c03070e61ea974bc`.
- `VALIDATION.md`: validation evidence and remaining limits.

## Build

Keep `Melogist-source/` and `innertubex/` as siblings, then run from `Melogist-source/`:

```bash
./gradlew :androidApp:assembleDebug -PuseLocalInnerTubeX
./gradlew :androidApp:assembleRelease -PuseLocalInnerTubeX
```

The packaged `gradle.properties` also enables the local library by default. Use a compatible JDK/Android SDK and your own release signing configuration. No APK, `local.properties`, Git metadata, or generated build output is included. The baseline delivery files and `permanentkey.zip` are retained unchanged; the signing archive is private and sensitive, so keep the complete package secure.

## Validation limit

The SABR focused regression and full 81-test suite passed by direct Kotlin/JUnit execution on the current combined InnerTubeX tree. A full Android build, signed APK, installation, and real-device download test were not completed; see `VALIDATION.md`.
