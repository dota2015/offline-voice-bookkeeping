cmake_minimum_required(VERSION 3.22.1)
project(yimi_native)

# AGP passes CMAKE_BUILD_TYPE=Debug for assembleDebug. ggml C sources then
# compile with no -O flag, which Clang treats as -O0. Force Release/-O3 even
# for the debug APK we ship, otherwise on-device prefill is many times slower.
set(CMAKE_BUILD_TYPE Release CACHE STRING "Force optimized native build" FORCE)
set(CMAKE_C_FLAGS_RELEASE "-O3 -DNDEBUG" CACHE STRING "" FORCE)
set(CMAKE_CXX_FLAGS_RELEASE "-O3 -DNDEBUG" CACHE STRING "" FORCE)
set(CMAKE_C_FLAGS_DEBUG "-O3 -DNDEBUG" CACHE STRING "" FORCE)
set(CMAKE_CXX_FLAGS_DEBUG "-O3 -DNDEBUG" CACHE STRING "" FORCE)
# Android 15+ devices may use 16 KB memory pages. Ensure the ELF program
# segments in our JNI library are aligned for both 4 KB and 16 KB devices.
set(CMAKE_SHARED_LINKER_FLAGS "${CMAKE_SHARED_LINKER_FLAGS} -Wl,-z,max-page-size=16384" CACHE STRING "" FORCE)

set(LLAMA_CPP_DIR "${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp")
if(NOT EXISTS "${LLAMA_CPP_DIR}/CMakeLists.txt")
    message(FATAL_ERROR "llama.cpp is missing at ${LLAMA_CPP_DIR}. Run: bash scripts/fetch_llama_cpp.sh")
endif()

add_library(yimi_llama SHARED llama_jni.cpp)

find_library(log-lib log)
find_library(android-lib android)

message(STATUS "Yimi: linking llama.cpp from ${LLAMA_CPP_DIR}")
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_APP OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_CPU ON CACHE BOOL "" FORCE)
set(LLAMA_OPENSSL OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)

# Cross-compiling with GGML_NATIVE=OFF does not enable dotprod by default.
# Snapdragon 8 Gen 2 and other armv8.2+ phones need these kernels for Q4 matmul.
if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(GGML_CPU_ARM_ARCH "armv8.2-a+dotprod+fp16" CACHE STRING "" FORCE)
    message(STATUS "Yimi: arm64 GGML_CPU_ARM_ARCH=${GGML_CPU_ARM_ARCH}")
endif()

add_subdirectory(${LLAMA_CPP_DIR} llama-build EXCLUDE_FROM_ALL)
target_compile_definitions(yimi_llama PRIVATE YIMI_USE_LLAMA_CPP=1)
target_compile_options(yimi_llama PRIVATE -O3 -DNDEBUG)
target_link_options(yimi_llama PRIVATE "-Wl,-z,max-page-size=16384")
target_include_directories(yimi_llama PRIVATE ${LLAMA_CPP_DIR}/include ${LLAMA_CPP_DIR}/ggml/include)
target_link_libraries(yimi_llama llama ${log-lib} ${android-lib})

# Make sure ggml/llama objects themselves are optimized even if a parent flag leaks in.
foreach(opt_target llama ggml ggml-base ggml-cpu)
    if(TARGET ${opt_target})
        target_compile_options(${opt_target} PRIVATE -O3 -DNDEBUG)
    endif()
endforeach()
