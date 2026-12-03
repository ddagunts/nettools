# dnsjava looks up some record/resolver classes reflectively.
-keep class org.xbill.DNS.** { *; }
-dontwarn org.xbill.DNS.**
-dontwarn com.sun.jna.**
-dontwarn lombok.**
-dontwarn org.slf4j.**
-dontwarn javax.naming.**
-dontwarn sun.net.spi.nameservice.**

# OkHttp optional platform integrations.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ViewModels are created reflectively with a SavedStateHandle constructor.
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(androidx.lifecycle.SavedStateHandle);
}
