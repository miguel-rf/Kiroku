# Retrofit reflects on service interfaces and kotlinx.serialization generates
# serializers referenced directly by those interfaces. Their consumer rules
# cover the required metadata. Keep only Kiroku's navigation keys explicitly.
-keepclassmembers class com.kiroku.app.** implements androidx.navigation3.runtime.NavKey {
    <fields>;
}

# Navigation 3 writes the class name of every key into the saved state and looks
# the class up by that name when it restores the screen. Shortened names change
# from build to build, so without this an app update could not restore a screen
# the previous version had saved, and would crash instead.
-keepnames class com.kiroku.app.** implements androidx.navigation3.runtime.NavKey

# The code is public, so shortened names would hide nothing. They would only make the
# crash reports that people send impossible to read.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
