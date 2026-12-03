# dnsjava uses reflection for some resolver classes
-keep class org.xbill.DNS.** { *; }
-dontwarn org.xbill.DNS.**

# OkHttp
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
