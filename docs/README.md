# Documentation Index

This directory is split by evidence, topic indexes, research notes, legacy experiments, and generated artifacts. The active route is hard-ROM modification.

## Fast Path

- `hard-rom-ota-trust.md` - canonical chronological evidence log.
- `index/hard-rom-log-toc.md` - heading index for the long evidence log.
- `index/current-state.md` - current ROM and feature status ledger split out of root README.
- `index/current-route.md` - primary route files and static source entrypoints.
- `rom-archive.md` - local/SSDUSB image retention and cold rollback map.
- `v0.5-debloat-candidates.md` - debloat candidate inventory.
- `research/sidebar-kotlin-rewrite-feasibility.md` - implementation-backed
  Kotlin/functional-core Sidebar rewrite study, base/`.1` live diagnosis, `.2`
  app-strip interaction candidate, live type-1/left-geometry acceptance,
  `.3`/`.4` visual diagnosis, and live-flashed/read-only `.5` gap plus
  three-tool repair awaiting manual interaction acceptance.
- `research/sidebar-top-music-player-design.md` - source-backed design for an
  AMLL-inspired native music player in the proven 1080x437 Sidebar top slot,
  using a pure Kotlin core plus MediaSession/Smartisan Music adapters without
  changing the existing app-strip, task, provider, or window contracts.

## Topic Indexes

- `index/research-index.md` - research and generated audit notes.
- `index/artifact-index.md` - tools, artifact directories, and helper scripts.
- `index/workspace-layout.md` - expanded workspace directory map.
- `index/next-work.md` - active work pointers split out of root README.
- `index/knowledge-base.md` - static ROM source knowledge-base map.
- `index/agent-memory-skill-map.md` - Codex memory, project skills, docs, and evidence boundaries.
- `project-rename-smartisax.md` - rename/open-source migration notes and local artifact policy.
- `index/legacy-systemless-index.md` - historical root/systemless route docs.

## Primary Directories

- `research/` - bootloader, OTA, WebView, TextBoom/OCR, debloat, language, dark-mode, Sidebar, and modification-gate notes.
- `legacy/systemless/` - older root/systemless update framework notes.
- `../reverse/smartisan-8.5.3-rom-static/` - generated static ROM source knowledge base.
- `../hard-rom/inspect/` - offline and live evidence outputs.

When a new experiment changes the project state, update the evidence log and whichever topic index points future work to the right source of truth.

- [Sidebar dictionary runtime configuration](sidebar-dictionary-configuration.md): private runtime provisioning, credential incident response, offline test and release gates.
