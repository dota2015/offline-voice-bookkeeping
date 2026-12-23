cmake_minimum_required(VERSION 3.22.1)
project(yimi_native)

# Compile-safe stub by default so assembleDebug works without cloning llama.cpp.
# To enable real inference:
#   git submodule add https://github.com/ggml-org/llama.cpp.git app/src/main/cpp/llama.cpp
#   then pass -DYIMI_USE_LLAMA_CPP=ON (Gradle does this automatically when the folder exists).

option(YIMI_USE_LLAMA_CPP "Link against llama.cpp when the submodule is present" OFF)

set(LLAMA_CPP_DIR "${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp")
if(EXISTS "${LLAMA_CPP_DIR}/CMakeLists.txt")
    set(YIMI_USE_LLAMA_CPP ON)
endif()

add_library(yimi_llama SHARED llama_jni.cpp)

find_library(log-lib log)
find_library(android-lib android)

if(YIMI_USE_LLAMA_CPP)
    message(STATUS "Yimi: linking llama.cpp from ${LLAMA_CPP_DIR}")
    set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
    set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
    set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
    set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
    set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
    set(GGML_CPU ON CACHE BOOL "" FORCE)
    set(LLAMA_OPENSSL OFF CACHE BOOL "" FORCE)
    set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
    add_subdirectory(${LLAMA_CPP_DIR} llama-build EXCLUDE_FROM_ALL)
    target_compile_definitions(yimi_llama PRIVATE YIMI_USE_LLAMA_CPP=1)
    target_include_directories(yimi_llama PRIVATE ${LLAMA_CPP_DIR}/include ${LLAMA_CPP_DIR}/ggml/include)
    target_link_libraries(yimi_llama llama ${log-lib} ${android-lib})
else()
    message(STATUS "Yimi: building llama JNI stub (llama.cpp submodule not found)")
    target_compile_definitions(yimi_llama PRIVATE YIMI_USE_LLAMA_CPP=0)
    target_link_libraries(yimi_llama ${log-lib} ${android-lib})
endif()
