# Conservative initial Play test build: retain app classes and disable optimization/shrinking.
-dontshrink
-dontoptimize
-keep class ua.svitlo.app.** { *; }
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,InnerClasses,EnclosingMethod
