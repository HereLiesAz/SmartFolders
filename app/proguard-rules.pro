# R8 rules for Smart Folders. Components named in the manifest and WorkManager workers are kept by
# their consumer rules. Add a rule here only when a release build or a device run proves one is needed.

# Smartspacer SDK models cross a binder boundary by Bundle keys and constructors; its docs ask for this keep.
-keep class com.kieronquinn.app.smartspacer.sdk.** { *; }
