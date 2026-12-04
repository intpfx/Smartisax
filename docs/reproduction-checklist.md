# Reproducing operations from a clean clone

This public repository preserves source, scripts, hashes and recorded procedures.
It is not a self-contained ROM backup. Historical PASS records do not prove the
present device state or that referenced local files still exist. Never flash or
recover a device until the inputs below are available and independently checked.

## Stock 8.5.3 and WebView M150 first install

**A direct first install from stock Smartisan OS 8.5.3 is not validated.**
Having an unlocked bootloader and a bootable stock B slot does not establish
compatibility. There is no recommended first-install image or download for
this starting point. The project has not established whether that route
requires a data wipe or how to fully restore stock 8.5.3 after a failed flash.
Do not use the historical upgrade steps as first-install instructions.

[The B-slot test record](hard-rom-ota-trust.md#L21086) confirms that v0.35.2
loaded system WebView 150.0.7871.28 and passed BrowserChrome and HtmlViewer
checks on the project device. That test upgraded from v0.35.1. The earlier
v0.35 integration already started from the modified v0.34 baseline.
The [archive log](rom-archive.md#L395-L418) records removal of the local
v0.35.2 sparse image; its recorded SHA-256 is historical evidence, not a
download.

**A clean clone and official OTA do not directly reproduce v0.35.2.**
The [build record](hard-rom-ota-trust.md#L20919) identifies the v0.35.1
baseline image and partition inputs. Going back to v0.35 also requires the
separately built Chromium M150 system WebView artifact. These inputs do not
ship with the repository. Starting again from the official OTA would require a new build baseline,
a separately supplied or rebuilt WebView artifact, and independent validation
of both first install and full stock recovery.

## Required inputs

- A verified Smartisan R2 with the matching Smartisan OS 8.5.3 / Android 11 baseline.
- Explicit USB serial from the intended device's ADB/fastboot listing. Confirm its
  identity with the owner; do not pick the first connected device.
- For wireless operations, the current host:port, an authorized ADB pairing, or
  the Portal URL and a fresh device-generated pairing code. Historical codes and
  redacted artifact-path fragments are not reusable credentials or exact paths.
- The variant's source OTA, extracted partitions/APKs, source sparse image,
  manifests and independently verified rollback image. For example the current
  MusicPlayer `.3` builder requires the `.2` sparse and matching APK inputs at
  exact paths and hashes. A hash is evidence, not a downloadable artifact.
- Required private signing/root material, where a selected build requires it.
  Reprovision privately; never commit keys, credentials, logs or device backups.
- A compatible host toolchain: ADB/fastboot, Bash, Python, JDK/Android SDK and
  variant-specific NDK/Gradle tooling, e2fsprogs, sparse/lpunpack and AVB/FEC tools.
  Several scripts use macOS/Homebrew paths and BSD `stat`; Linux is not a
  validated drop-in replacement. Check each builder's prerequisites.

ROM images, OTA ZIPs, APKs, extracted partition trees, generated evidence,
private keys and most third-party tool drops are deliberately excluded by
`.gitignore`. If the original workspace and external archives are gone, the
repository alone does not establish that exact reconstruction is possible.
Stop and obtain/rebuild the missing inputs; do not relax hash or slot guards.

## Explicit device configuration

After identifying the intended device, set `SERIAL` to its actual USB serial in
the invoking shell (for example `export SERIAL="actual-verified-serial"`). Use
that same exported value for root helpers, preflight, flash and post-boot checks.
For direct ADB/fastboot commands use `adb -s "$SERIAL" ...` and
`fastboot -s "$SERIAL" ...`. Literal `REDACTED_DEVICE_SERIAL` and angle-bracket
examples in historical docs must never be copied as real values.

For mirroring:

- `SERIAL="$SERIAL" tools/r2-mirror.sh usb`
- `WIRELESS_SERIAL="$R2_WIRELESS_TARGET" tools/r2-mirror.sh wireless`
- `tools/r2-mirror.sh connect-wireless "$R2_WIRELESS_TARGET"` only for the specific
  authorized host:port. Connection is never an automatic fallback.
- `SERIAL="$SERIAL" tools/r2-mirror.sh portal-url usb`

`R2_WIRELESS_TARGET` must be set to the current verified host:port. Mirror auto
mode requires an explicit target: SERIAL takes precedence, otherwise
WIRELESS_SERIAL is used. Missing, placeholder or offline targets stop; no other
online device is selected. `devices` and `help` remain available for discovery.
For Portal smoke tests pass `--url` explicitly and use a fresh `--code`; the
`device.invalid` historical default is deliberately unusable.

## Build, flash and recovery gates

1. Read AGENTS.md, the project skill, `docs/index/current-state.md`,
   `docs/rom-archive.md` and the selected variant's builder/verifier.
2. Restore the required external inputs and verify their hashes, partition
   layout and provenance. Keep an independently verified rollback image.
3. Run offline build/verification first. Do not substitute history's partition
   offsets or acceptance claims for current manifests and image inspection.
4. Obtain explicit approval for the exact variant and device operation. Export
   SERIAL, then run `tools/r2-live-flash-preflight.sh <exact-variant>`.
5. Prefer the variant's guarded flash helper and its exact `--confirm` phrase.
   The MusicPlayer `.3` helper delegates to the guarded Sidebar engine: exact
   image hash, connected preflight, B slot, unlocked=yes and is-userspace=no
   precede flash super, erase misc and reboot. Never bypass these conditions.
6. Verify boot completion, B slot, boot animation, root/SELinux, keyguard,
   package paths/hashes and feature behavior separately. Boot success alone
   does not prove the feature is accepted.
7. For rollback, select an available, verified image from the current manifest,
   not just an old name. The root helper's `recovery-help` mentions
   `extracted/boot.img`; this is an external input and boot-only recovery is not
   proof that the full ROM was restored. The v0.2 cold fallback refers to an
   external SSDUSB archive. If neither exists, stop rather than promising recovery.

## What has been validated for this sanitized candidate

History scanning and syntax checks establish targeted redaction and parsing,
not successful ROM rebuilds. Isolated mocked-device tests cover explicit mirror
target selection, no-target refusal and flash guard ordering. No real device
was contacted and no boot, flash, recovery or visual acceptance is claimed.

Run the offline guard suite with `python3 tests/check_r2_device_target_guards.py`.
It substitutes mocked ADB/fastboot/scrcpy, uses synthetic images and never
executes real device commands.

## Host paths and public assets

Historical host paths use `${HOME}` as a portable example, not proof that files
exist at that location. Set up a fresh workspace and resolve its actual root
with `git rev-parse --show-toplevel`; replace historical worktree paths before
running their commands. Cleanup verifiers now compare evidence against their
runtime ROOT_DIR, not the former author's absolute path. The Cromite repacker
uses `PYTHON` when set and otherwise `python3`; install the dependencies required
by that helper. The inventory report's optional Kami asset directory resolves
under the current user's home and still needs to be supplied separately.

The committed binary files are two UI fonts and the Gradle wrapper, not ROMs.
The wrapper matches official Gradle 8.13 and can be regenerated from that
release. The font files are used for UI rendering and glyph tests, lack source
font/build inputs in this repository, and have unresolved redistribution rights
as recorded in the Music NOTICE. Do not assume Apache-2.0 grants rights to those
fonts or silently delete them as if they were device backups.

The privacy cleanup covers identified device/network values, historical pairing
codes and personal home-directory paths. Mock/test values, public vendor and
license attributions, and Git author attribution remain. Pattern scanning is
not a guarantee that no unknown personal datum or arbitrary embedded content
can exist. Never commit fresh pairing codes or private paths in future logs.
