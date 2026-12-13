#include <jni.h>

// CC0-1.0, https://github.com/lieff/minimp3/tree/601b520ca4cb72937a11bfb8e257d27d0205d895
#define MINIMP3_IMPLEMENTATION
#include "minimp3.h"

JNIEXPORT jint JNICALL
Java_com_tvbox_app_ui_Mp2Native_stateSize(JNIEnv *env, jobject instance) {
    return (jint)sizeof(mp3dec_t);
}

// Media3 supplies one complete MPEG audio frame. All buffers are owned by the decoder.
JNIEXPORT jint JNICALL
Java_com_tvbox_app_ui_Mp2Native_decode(JNIEnv *env, jobject instance, jobject state,
                                     jobject input, jint offset, jint length, jobject output,
                                     jint rate, jint channels, jboolean reset) {
    if (offset < 0 || length < 4 ||
        (*env)->GetDirectBufferCapacity(env, state) < (jlong)sizeof(mp3dec_t) ||
        (*env)->GetDirectBufferCapacity(env, input) < (jlong)offset + length ||
        (*env)->GetDirectBufferCapacity(env, output) < MINIMP3_MAX_SAMPLES_PER_FRAME * 2) {
        return -1;
    }
    mp3dec_t *decoder = (*env)->GetDirectBufferAddress(env, state);
    const uint8_t *data = (*env)->GetDirectBufferAddress(env, input);
    int16_t *pcm = (*env)->GetDirectBufferAddress(env, output);
    if (!decoder || !data || !pcm) return -1;

    const uint8_t *frame = data + offset;
    if (!hdr_valid(frame) || HDR_GET_LAYER(frame) != 2 || HDR_IS_FREE_FORMAT(frame) ||
        hdr_frame_bytes(frame, 0) + hdr_padding(frame) != length ||
        hdr_sample_rate_hz(frame) != (unsigned)rate ||
        (HDR_IS_MONO(frame) ? 1 : 2) != channels) {
        return -1;
    }

    if (reset) mp3dec_init(decoder);
    mp3dec_frame_info_t info = {0};
    int samples = mp3dec_decode_frame(decoder, frame, length, pcm, &info);
    if (samples != 1152 || info.layer != 2 || info.frame_offset != 0 ||
        info.frame_bytes != length || info.channels != channels || info.hz != rate) {
        return -1;
    }
    return samples * channels * (jint)sizeof(*pcm);
}
