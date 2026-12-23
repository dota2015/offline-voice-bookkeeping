cmake_minimum_required(VERSION 3.22.1)
project(yimi_native)

# Real llama.cpp is required. A stub JNI library previously shipped in v1.0.3
# and made every on-device parse fall through to an empty ¥0.00 draft.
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
add_subdirectory(${LLAMA_CPP_DIR} llama-build EXCLUDE_FROM_ALL)
target_compile_definitions(yimi_llama PRIVATE YIMI_USE_LLAMA_CPP=1)
target_include_directories(yimi_llama PRIVATE ${LLAMA_CPP_DIR}/include ${LLAMA_CPP_DIR}/ggml/include)
target_link_libraries(yimi_llama llama ${log-lib} ${android-lib})
