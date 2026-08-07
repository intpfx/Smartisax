package com.smartisanos.sidebar.setting

data class AppIdentity(
    val packageName: String,
    val componentName: String,
    val userId: Int,
)

data class LauncherCandidate(
    val packageName: String,
    val componentName: String,
    val label: String,
)

data class PickerApp(
    val identity: AppIdentity,
    val label: String,
    val selected: Boolean,
)

enum class PickerToggleDecision {
    ADD,
    REMOVE,
    REJECT_LIMIT,
}

object ApplicationPickerModel {
    fun build(
        candidates: List<LauncherCandidate>,
        selected: Set<AppIdentity>,
        ownPackage: String,
    ): List<PickerApp> = candidates
        .asSequence()
        .filterNot { it.packageName == ownPackage }
        .distinctBy { it.packageName to it.componentName }
        .map { candidate ->
            val identity = AppIdentity(candidate.packageName, candidate.componentName, 0)
            PickerApp(
                identity = identity,
                label = candidate.label.trim().ifBlank { candidate.packageName },
                selected = identity in selected,
            )
        }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        .toList()

    fun decideToggle(app: PickerApp, selectedCount: Int): PickerToggleDecision = when {
        app.selected -> PickerToggleDecision.REMOVE
        selectedCount >= MAX_APPS -> PickerToggleDecision.REJECT_LIMIT
        else -> PickerToggleDecision.ADD
    }

    private const val MAX_APPS = 20
}
