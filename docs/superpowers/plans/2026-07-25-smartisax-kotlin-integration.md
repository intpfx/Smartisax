# Smartisax Kotlin Migration Integration Plan

## Purpose and fixed inputs

Integrate the three independently approved Kotlin lanes without merging their
long-lived branches. The integration branch starts at the shared reviewed base
`73e10d62d2cb0fad2f38e289abf69113ea41b56a` and must remain offline-only.

- Agent / Platform approved head: `42455e4a4deb5bb1b0f514030ca01de4ee6fb2dc`
- Portal / Media approved head: `a4085a966c2f7a529ab3a94dfd40e55eca923317`
- Touch Marker approved head: `212559e5fb78f0d4bde16f4bd40f6203a3a5bde2`
- Touch production commit: `07f303916d0a97ba44011b6a62e27362e5bfd524`
- Touch shared adaptation patch: SHA-256
  `15448b0d776080dd7c3e2091e65c144bc6520082525bf81d7f667f3317c6a7ba`

Do not merge any lane branch. Do not touch ShellActivity or start Native Dock
work. Do not use Superpowers tooling; `.superpowers/sdd` is evidence storage
only. All Gradle commands use `--offline --no-daemon`; no browser, public
network, ADB, USB, fastboot, install, flash, reboot, erase or data operation is
permitted.

## Exact serial application order

1. Apply the Platform test/production commits in this order:
   `6dbf8cf`, `83cee7d`, `9400058`, `203b128`, `8585110`, `3b3fd25`,
   `4748edc`, `42455e4`.
2. Apply the Portal test/production commits in this order:
   `dceb57e`, `08779f5`, `53805db`, `3860a3a`, `77a8654`, `9164e02`,
   `6429fce`, `6c55b54`, `a4085a9`.
3. Apply the Touch test/production commits in this order:
   `ecd0400`, `07f3039`.
4. Commit a single integration adaptation after true RED evidence. It owns the
   final source-count/freezer/lint/offline-checker reconciliation and may not
   overwrite lane-owned production behavior.

Documentation-only lane commits are evidence, not inputs to this source merge.
The integration record must cite them, not cherry-pick them.

## Known cross-lane reconciliation

- `SmartisaxAgentProvider.kt` is the only content conflict. Preserve the
  Platform `SmartisaxAgentRuntime` implementation and the widened `internal`
  `SmartisaxAgentConfig` / `SmartisaxScreenCapture` owners; retain Portal's
  compatible visibility contract, rather than choosing either whole file.
- Apply the Portal `SmartisaxInputController` private-to-`internal` change
  unchanged. It is needed by the Portal/Kotlin call graph and must not weaken
  the private constructor or companion state.
- The Screen Capture compatibility-test edit is byte-identical in both lanes;
  retain one copy.
- Preserve the Agent Runtime ABI, including its Java bridges and documented
  Kotlin synthetic surface. Preserve Java caller `invokestatic` and Kotlin
  `Companion` linkage where the owning lane requires each shape.
- Recompute every count/freezer/lint/offline assertion from the final tree.
  The source inventory target is exactly one Java file / 217 Java lines /
  31 Kotlin files: only `ShellActivity.java` remains. Never carry an
  intermediate lane count into the final baseline.
- Reconcile the Touch eleven shared paths and the Portal shared-adaptation
  fixtures against the combined tree. The Touch patch is proof, not a patch to
  apply blindly after Platform or Portal adaptations have changed its context.

## Evidence-first gate sequence

1. Before shared reconciliation, run the complete Python migration suite,
   relevant JVM suite, lint and offline checker to record the genuine combined
   failure(s). Keep the first failures in ignored integration evidence.
2. Make only the necessary shared adaptation; then run all Python tests,
   complete JVM unit suite, lint and release build.
3. Verify release APK signature, zipalign, APK verifier, semantic Manifest
   equality, exact four ABIs, checksum equality, source inventory, frozen
   consumers, clean tracked tree and free disk >= 50 GiB.
4. Run `git diff --check` and conduct fresh independent specification and
   code-quality reviews of the integration range before any later migration.

No integration result is a physical-device claim. Stop after the final dual
review; do not merge to `main` or push.
