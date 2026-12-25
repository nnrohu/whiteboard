# Project-specific R8 keep rules. Prefer library consumer rules; add rules here only with a
# comment explaining which class needs them and why.

# com.google.firebase:firebase-components:16.1.0 (transitive via ML Kit Digital Ink 19.0.0)
# ships `-keep class * implements com.google.firebase.components.ComponentRegistrar` without
# keeping the no-arg constructor. Under R8 full mode, <init>() is stripped from
# CommonComponentRegistrar and DigitalInkRecognitionRegistrar, causing
# ComponentDiscovery to fail and RemoteModelManager.getInstance() to throw NullPointerException.
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
}
