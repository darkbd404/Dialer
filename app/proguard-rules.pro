# Add project specific ProGuard rules here.
-keepattributes SourceFile,LineNumberTable

# Keep SipWebBridge methods exposed to WebView JS
-keepclassmembers class com.example.SipWebBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Telecom ConnectionService & Service components
-keep class com.example.IPDialConnectionService { *; }
-keep class com.example.IPDialBackgroundService { *; }
-keep class com.example.IPDialBootReceiver { *; }
-keep class com.example.SipEngine { *; }
