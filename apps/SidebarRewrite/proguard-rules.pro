# The production dex is transplanted into the OEM carrier manifest. Component,
# Binder and provider names therefore form a binary contract and must stay exact.
-keep class com.smartisanos.sidebar.** { *; }
-keep class android.support.v4.app.CoreComponentFactory { *; }
-keep class com.squareup.leakcanary.** { *; }
