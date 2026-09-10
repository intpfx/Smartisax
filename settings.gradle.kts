pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "Smartisax"
include(":apps:SmartisaxShell")
include(":apps:SidebarRewrite")
include(":apps:SidebarRewriteStubs")
include(":apps:SidebarTopMusic")
include(":apps:SidebarTopMusicPreview")
include(":apps:MusicPlayerDarkModePreview")
include(":apps:SmartisaxMusic")
