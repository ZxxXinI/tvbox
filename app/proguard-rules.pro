# JNI entry points in mp2_jni.c use this class and these method names.
-keep class com.tvbox.app.ui.Mp2Native { native <methods>; }

# Keep Retrofit service method signatures and annotations for runtime request creation.
-keepattributes Signature,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault

# App models are serialized through kotlinx.serialization generated serializers.
# Keep companion serializer lookup stable after R8 optimization.
-keepclassmembers class com.tvbox.app.data.** {
    public static ** Companion;
}
