cmake_minimum_required(VERSION 3.22.1)
project(tvbox_mp2 LANGUAGES C)

add_library(tvbox_mp2 SHARED mp2_jni.c)
target_compile_features(tvbox_mp2 PRIVATE c_std_99)
target_compile_options(tvbox_mp2 PRIVATE -Oz -fvisibility=hidden -ffunction-sections -fdata-sections)
target_link_options(tvbox_mp2 PRIVATE -Wl,--gc-sections -Wl,-z,max-page-size=16384)
target_link_libraries(tvbox_mp2 PRIVATE m)
