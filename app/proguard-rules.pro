# R8 / ProGuard rules for Lock release builds

# Preserve manifest-declared Activities, Services, and BroadcastReceivers
-keep class com.example.MainActivity { *; }
-keep class com.example.BlockShieldActivity { *; }
-keep class com.example.security.AppLockAccessibilityService { *; }
-keep class com.example.security.LockDeviceAdminReceiver { *; }
-keep class com.example.security.BootLockReceiver { *; }
-keep class com.example.security.MidnightUnlockReceiver { *; }
-keep class com.example.security.LockGuardForegroundService { *; }

# Keep AndroidViewModel constructor used by Compose viewModel() reflection
-keep class com.example.ui.MidnightLockViewModel {
    public <init>(android.app.Application);
}

# Strip debug & verbose logging in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
