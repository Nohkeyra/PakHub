# Rules for R8, which leaves out of the daily APK whatever the app never uses.
# Libraries bring their own rules; only what they miss belongs here.

# Names stay as written. Widgets already on a home screen and scheduled work are remembered by class
# name, and a crash report stays readable.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# What the server sends and receives. Retrofit and Moshi find these through the signature of a call,
# so an answer that the app only awaits and never reads looks unused to R8.
-keep @com.squareup.moshi.JsonClass class * { *; }

# Moshi reads the values of an enum by their names, also of an enum inside a kept class.
-keepclassmembers enum com.example.** { <fields>; }

# R8 may join two exceptions into one class; the log then names the wrong one.
-keep,allowshrinking class * extends java.lang.Throwable
