# 一米记账 · 纯端侧 AI 语音记账

完全离线的 Android 本地语音记账应用。语音识别、语义解析、账本存储全部在手机上完成，不依赖云端大模型。正式打包的 APK 会内置 SenseVoice-Small INT8 与 MiniCPM5-2B Q4_K_M，安装后即可离线使用。网络仅用于构建前拉取权重、可选的自定义模型替换，以及用户自行配置的 WebDAV 备份。

## 流水线

```
[触发: 首页按住说话 / 桌面小组件 / 快捷设置磁贴]
        ↓
[录音: 16kHz Mono 16-bit PCM]
        ↓
[端侧 ASR: Sherpa-ONNX + SenseVoice-Small INT8]
        ↓
[L1 快速通道: 本地正则引擎]
        ↓ 复杂句 / 多笔账回退
[L2 语义大脑: llama.cpp + MiniCPM5-2B Q4_K_M + ChatML（关闭思考）+ 日期对照表 + GBNF JSON]
        ↓
[半屏确认单]
        ↓
[Room SQLite]
        ↓
[时间线 / 统计图 / CSV 导出 / WebDAV 备份]
```

简单口语（如「午饭 25」「昨天买咖啡18.5」）走 L1，毫秒级出结果。多笔或复杂句子走 L2。若尚未接入 `llama.cpp` 或未下载 GGUF，多笔短句会尝试按逗号拆分后再走 L1，保证「昨天打车25，今天买咖啡18」仍可手工确认入账。

## 工程结构

```
app/src/main/java/com/yimi/ledger/
  audio/          AudioRecord 采集与振幅流
  asr/            AsrEngine + SherpaOnnxAsrEngine
  nlp/            L1 正则、L2 提示词、GBNF、JSON 解析、日期对照表
  llama/          LlamaBridge JNI + 30 秒空闲卸载
  models/         模型下载 / 删除 / 体积展示
  data/           Room、分类、设置
  ui/             首页、确认单、统计、设置、模型管理
  widget/         Glance 桌面小组件
  tile/           快捷设置磁贴
  backup/         CSV、WebDAV、WorkManager
  notify/         微信/支付宝通知解析（默认关闭）
app/src/main/cpp/ CMake + llama JNI（无子模块时编译安全桩）
app/src/main/assets/bookkeeping.gbnf
```

- `minSdk 26` / `targetSdk 35` / `compileSdk 35`
- Kotlin + Jetpack Compose + Material 3 + Room + Glance + WorkManager + OkHttp

允许分类：

- 支出：餐饮、交通、购物、娱乐、居住、医疗、通讯、其他
- 收入：工资、兼职、红包、理财、其他

## 用 Android Studio 构建

1. 安装 Android Studio Ladybug 或更新版本，并安装 SDK 35、NDK、CMake。
2. 拉取将打进 APK 的真实权重（Git 不保存约 1.8GB 二进制）：

```bash
bash scripts/fetch_models.sh
# 或
./gradlew fetchBundledModels
```

3. 打开本仓库根目录，等待 Gradle Sync。
4. 连接真机（推荐 arm64），运行 `app`。首次启动会显示「正在初始化离线模型...」，把 assets 解压到 `filesDir/models/`。

命令行：

```bash
bash scripts/fetch_models.sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Debug APK 输出：`app/build/outputs/apk/debug/app-debug.apk`

未安装 NDK 时，Gradle 会跳过 native 编译，应用仍可安装；此时 L2 走 Kotlin 侧降级（多笔短句拆分 + 手动确认）。安装 NDK 后会编译 `libyimi_llama.so` 桩库，保证 JNI 可加载。

## 接入 llama.cpp 完整推理

默认 CMake 在找不到 `app/src/main/cpp/llama.cpp` 时编译 **stub**，`nativeIsAvailable()` 返回 false，应用可正常编译运行。

启用真实端侧 LLM：

```bash
git submodule add https://github.com/ggml-org/llama.cpp.git app/src/main/cpp/llama.cpp
git submodule update --init --recursive
./gradlew assembleDebug
```

CMake 检测到子模块后会自动：

- `add_subdirectory(llama.cpp)`
- 关闭 OpenMP / CURL / examples
- 链接 `llama`，启用 GBNF sampler（`llama_sampler_init_grammar`）

建议使用较新的 llama.cpp（`llama_model_load_from_file` / `llama_init_from_model` API）。若 API 更名，只需改 `app/src/main/cpp/llama_jni.cpp`。

内存策略：

- 按下「按住说话」时异步预加载 GGUF，把加载时间藏进 2–3 秒说话窗口。
- 解析并保存后启动 **30 秒空闲计时**，到期调用 `release()` / `llama_free`，降低后台被杀与 OOM 风险。

## 接入 Sherpa-ONNX

工程内置官方 Android AAR：`app/libs/sherpa-onnx-1.12.15.aar`（含 `libsherpa-onnx-jni.so` 与 Kotlin API）。若该文件缺失，可从 [sherpa-onnx v1.12.15](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v1.12.15) 重新下载。

构建时若已运行 `scripts/fetch_models.sh`，下列文件会以 **不压缩** 方式打进 APK assets：

```
assets/models/asr/model.int8.onnx
assets/models/asr/tokens.txt
assets/models/llm/MiniCPM5-2B-Q4_K_M.gguf
```

首次启动解压到：

```
filesDir/models/asr/model.int8.onnx
filesDir/models/asr/tokens.txt
filesDir/models/llm/MiniCPM5-2B-Q4_K_M.gguf
```

已解压且大小匹配时会跳过。模型管理页对内置模型显示「已内置就绪」，并支持重新解压或自定义替换。若构建时未放入 assets，应用仍可启动，可用文本框输入记账语句。

如需升级 AAR：从 [sherpa-onnx Releases](https://github.com/k2-fsa/sherpa-onnx/releases) 下载新的 `sherpa-onnx-*.aar`，替换 `app/libs/` 中的文件，并同步修改 `SherpaOnnxAsrEngine` 所调用的 Kotlin API。

## 下载或 adb push 模型

权重默认应通过 `scripts/fetch_models.sh` 放入 `app/src/main/assets/models/` 再打包。该目录已被 `.gitignore` 忽略，避免把大文件写入 Git 历史。

### 应用内下载（可选，用于自定义替换）

打开「设置 → 模型管理」：

- SenseVoice-Small INT8（约 228MB）
- MiniCPM5-2B (Q4_K_M)（约 1.56GB）

支持进度、取消、删除与占用体积显示。

### 手动下载

SenseVoice-Small：

```bash
wget https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2
tar xvf sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2
```

MiniCPM5-2B Q4_K_M（官方 OpenBMB，Apache 2.0，`LlamaForCausalLM`）：

```bash
wget https://huggingface.co/openbmb/MiniCPM5-2B-GGUF/resolve/main/MiniCPM5-2B-Q4_K_M.gguf
# SHA-256: ec2d5801640099e97d8d7e8003ad4d81f336e757811f03a26173dddf386602fd
```

中国大陆用户可改用 ModelScope 镜像：

```bash
# https://www.modelscope.cn/models/OpenBMB/MiniCPM5-2B-GGUF
wget https://www.modelscope.cn/models/OpenBMB/MiniCPM5-2B-GGUF/resolve/master/MiniCPM5-2B-Q4_K_M.gguf
```

### adb push（推荐无网环境）

内部目录 `filesDir` 对普通 adb 不可直接写，可推到应用外部目录，启动时会自动导入：

```bash
adb shell mkdir -p /sdcard/Android/data/com.yimi.ledger/files/models/asr
adb shell mkdir -p /sdcard/Android/data/com.yimi.ledger/files/models/llm

adb push model.int8.onnx /sdcard/Android/data/com.yimi.ledger/files/models/asr/
adb push tokens.txt /sdcard/Android/data/com.yimi.ledger/files/models/asr/
adb push MiniCPM5-2B-Q4_K_M.gguf /sdcard/Android/data/com.yimi.ledger/files/models/llm/
```

也可在已 root / `run-as` 环境下写入：

```bash
adb shell run-as com.yimi.ledger mkdir -p files/models/asr files/models/llm
```

然后重启应用，在「模型管理」确认状态为已安装。

## 使用说明

1. 首页按住中央「按住说话」，松开后识别并弹出确认单。
2. 也可在底部输入：`昨天打车25，今天买咖啡18`，点「解析」。
3. 确认单支持改金额、收支、分类、日期、备注，可一次保存多笔。
4. 桌面添加「一米记账」小组件，或在快捷设置中打开「语音记账」磁贴，进入轻量 `QuickVoiceActivity`。
5. 统计页查看分类环形图、收支趋势和排行。
6. 设置中导出 UTF-8 BOM CSV（Excel 友好），或配置坚果云 WebDAV：`https://dav.jianguoyun.com/dav/`。
7. 支付通知监听默认关闭；开启后需授予系统「通知使用权」，仅弹出确认，不会自动入账。

## 单元测试覆盖

- `DateReferenceBuilder`
- `L1RegexParser`（单笔、相对日期、小数、收支、回退）
- `TransactionJsonParser`（多笔 JSON、残缺恢复、剥离 `<think>`）
- `BookkeepingPrompt`（ChatML + 关闭思考模式）
- `ModelLifecycleManager`（预加载 + 30 秒卸载）
- `CsvExporter`
- `PaymentNotificationParser`
- `BundledModelInstaller`（内置资源检测、按大小跳过、尺寸变化后重新解压）

## 隐私

账本、录音与模型推理均在本机完成。WebDAV 仅在你填写服务器并主动备份/开启定期备份时才会联网。
