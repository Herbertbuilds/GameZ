# GameZ keeps minification off for now. If you enable it, these entries are
# required: Shizuku instantiates ShellUserService by class name, and the AIDL
# stub types are looked up at runtime.
-keep class dev.herbert.gamez.ShellUserService { *; }
-keep class dev.herbert.gamez.IShellService { *; }
-keep class dev.herbert.gamez.IShellService$* { *; }
