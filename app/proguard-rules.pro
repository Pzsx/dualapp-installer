# Shizuku UserService: Shizuku instantiates this class by name (reflection) inside its shell process.
-keep class com.pzlab.dualappinstaller.ShellUserService { *; }
-keep class com.pzlab.dualappinstaller.IUserService$Stub { *; }
-keep interface com.pzlab.dualappinstaller.IUserService { *; }
-keep class rikka.shizuku.** { *; }
