cmake_minimum_required(VERSION 3.22.1)

project("localgem_sd_jni" VERSION 1.0.0 LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Hide internal ggml/sd symbols inside liblocalgem_sd_jni.so so there is ZERO
# symbol conflict with llama.cpp's libggml.so even if both are packaged in one APK!
set(CMAKE_C_VISIBILITY_PRESET hidden)
set(CMAKE_CXX_VISIBILITY_PRESET hidden)
set(CMAKE_VISIBILITY_INLINES_HIDDEN ON)

set(SD_SRC ${CMAKE_CURRENT_LIST_DIR}/../../../../stable-diffusion.cpp)
add_subdirectory(${SD_SRC} build-sd)

add_library(${CMAKE_PROJECT_NAME} SHARED
    localgem_sd_jni.cpp
)

target_include_directories(${CMAKE_PROJECT_NAME} PRIVATE
    ${SD_SRC}/include
)

target_link_libraries(${CMAKE_PROJECT_NAME} PRIVATE
    stable-diffusion
    android
    log
)

# Ensure JNI entrypoints remain exported while internal ggml symbols stay hidden
target_link_options(${CMAKE_PROJECT_NAME} PRIVATE
    -Wl,--exclude-libs,ALL
)
