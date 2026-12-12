# Keep Retrofit service method signatures and annotations for runtime request creation.
-keepattributes Signature,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault

# NextLib's native audio bridge references the FFmpeg decoder classes by name.
-keep class io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegAudioDecoder { *; }
-keep class io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegLibrary { *; }

# App models are serialized through kotlinx.serialization generated serializers.
# Keep companion serializer lookup stable after R8 optimization.
-keepclassmembers class com.tvbox.app.data.** {
    public static ** Companion;
}
