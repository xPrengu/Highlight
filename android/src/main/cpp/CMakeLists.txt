cmake_minimum_required(VERSION 3.22.1)
project(highlight_whisper LANGUAGES C CXX)

include(FetchContent)

set(BUILD_SHARED_LIBS OFF CACHE BOOL "Build Whisper dependencies as static libraries" FORCE)
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN OFF CACHE BOOL "" FORCE)

FetchContent_Declare(
    whisper_cpp
    GIT_REPOSITORY https://github.com/ggml-org/whisper.cpp.git
    GIT_TAG v1.9.6
    GIT_SHALLOW TRUE
)
FetchContent_MakeAvailable(whisper_cpp)

add_library(highlight_whisper SHARED whisper_jni.cpp)
target_compile_features(highlight_whisper PRIVATE cxx_std_17)
target_include_directories(highlight_whisper PRIVATE "${whisper_cpp_SOURCE_DIR}/include")
target_link_libraries(highlight_whisper PRIVATE whisper android log)

