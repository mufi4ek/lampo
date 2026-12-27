# Staged R8 optimization: preserve app classes and names until release-device smoke tests.
-keep class ua.svitlo.app.** { *; }
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,InnerClasses,EnclosingMethod
