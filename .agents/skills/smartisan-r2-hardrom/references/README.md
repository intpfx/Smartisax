# Smartisan R2 Hard-ROM Skill References

The project skill entrypoint is `../SKILL.md`. These files hold the long operational history and deep reference material split out of the former monolithic skill.

- `device-baselines.md` - device facts, rollback images, retained sparse images, and storage policy.
- `baseline-history.md` - preserved version-by-version evidence moved from the skill; historical "current" labels are not live state.
- `ocr-baseline-history.md` - preserved TextBoom/OCR acceptance and failure gates.
- `build-flash-protocol.md` - exact-current image build rules, shared-block handling, and live flash protocol.
- `modernization-and-lessons.md` - Magisk/APatch lessons, Browser/WebView route, Smartisax, TextBoom, and PP-OCR status.
- `system-modification-gates.md` - debloat order, source-intelligence gates, and shared-UID/core-APK signature boundaries.
- `language-darkmode.md` - language-resource pruning and native dark-mode strategy.
- `launcher-sidebar-debloat.md` - launcher-entry hiding, Sidebar/One Step, cloud/wallet/HandShaker, and topbar gates.
- `documentation-rules.md` - evidence logging and document layout rules.

Read only the reference file that matches the current task, then verify against live state or generated manifests when relevant.
