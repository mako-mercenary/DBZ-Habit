# The app finds hidden Bluetooth members by name at run time. Keep the names of
# its own transport classes so the log stays readable in a minified build.
-keepnames class com.wiiprobe.bt.** { *; }
