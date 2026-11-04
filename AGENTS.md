# AGENTS.md

## Mission

Smartisax customizes Smartisan R2 Smartisan OS 8.5.3 through verified hard-ROM
image builds, fastboot flashing, and live-device validation.

## Task Entry

Before reproducing operations from a clean clone, read
`docs/reproduction-checklist.md`. Real device targets and omitted ROM/tool inputs
must be supplied explicitly; recorded history is not a ready-to-flash backup.

Read `README.md` for the project overview. Load `.agents/skills/smartisan-r2-hardrom/SKILL.md` for ROM, root, fastboot, system-app, overlay, or framework work, then only its matching reference. Use `docs/README.md` and `docs/index/` to locate evidence; consult the chronological log or debloat list only when the task needs them.

## Operating Rules

- Treat the live device and generated manifests as source of truth.
- Do not flash, reboot to bootloader, erase partitions, or run cleanup scripts
  that modify `/data` without explicit user confirmation for that step.
- Keep the latest successful sparse image local for fast rollback. The v0.2
  no-appstore image is the cold rollback baseline and may need restoring from
  SSDUSB; check `docs/rom-archive.md` before referencing old paths.
- At rest, keep at most three large ROM image bodies in `hard-rom/build/`,
  counting both directly flashable `super-*.sparse.img` files and raw partition
  `*.img` intermediates. Reserve the retained roles for current physical, one
  rollback, and at most one pending/comparison body. Raw partition images may
  exist transiently during an active build and independent verification, but
  must be retired after the sparse candidate is accepted because they can be
  re-extracted. Before producing another body, count both forms. For an
  explicitly requested new ROM build, a full cap authorizes the bounded
  `tools/r2-retire-oldest-rom-body.sh --current-physical <variant> --execute`
  cleanup: permanently delete only the unique oldest local sparse that is not
  the current physical image, and only after its hash matches the retained
  manifest. Preserve scripts, manifests, hashes, and text evidence. Refuse and
  ask the user if raw images exist, the oldest target is ambiguous, its hash
  does not match, or no non-current sparse is eligible. Never auto-delete the
  current physical image, cold archives, or source OTA ZIPs outside
  `hard-rom/build/`; those ZIPs are not retained build-image slots.
- After every flash, verify slot, `sys.boot_completed`, root, keyguard/launcher
  state, and package results before proceeding.
- Record successful and failed experiments in `docs/hard-rom-ota-trust.md`.
- Keep project docs and project skills updated when the workflow changes.

## Verification And Device Access

Follow the skill's build/preflight/flash/post-boot loop. Offline image verification, successful boot, and feature acceptance are separate gates; report the evidence actually obtained.

Physical-phone USB/ADB/fastboot access uses the configured non-sandboxed execution path. Obtain authorization for the specific device operation; never flash, reboot, erase, uninstall, clear `/data`, or run mutating cleanup without its explicit confirmation. Reuse a confirmation already given for that exact operation, and do not contact the device for an offline-only task.

## Technical Boundaries

- Prefer hard-ROM changes for this project: edit partition images, rebuild
  `super`, flash, boot, verify.
- Prefer Android-native mechanisms such as static RRO overlays before directly
  repacking `framework-res.apk`.
- Do not treat bootloader unlock or root as proof that a system modification is
  safe. Android package, resource, SELinux, overlay, and boot-order contracts
  still apply.
- Avoid touching framework, services, SystemUI, Launcher, Keyguard, Settings,
  telephony, package installer, permission controller, and providers unless the
  user explicitly selects that higher-risk tier.
