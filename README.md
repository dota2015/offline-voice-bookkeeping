# 霞姐记账 · 纯端侧 AI 语音记账

完全离线的 Android 本地语音记账应用。语音识别、语义解析、账本存储全部在手机上完成，不依赖云端大模型。默认构建是几十 MB 的瘦身 APK，不含约 1.8GB 权重；首次使用时在 App 内从魔搭社区（ModelScope）下载 SenseVoice-Small INT8 与 MiniCPM5-2B Q4_K_M，支持断点续传。下载完成后记账 100% 离线。网络仅用于模型下载、可选的自定义模型替换，以及用户自行配置的 WebDAV 备份。

## 流水线

```
[触发: 首页按住说话 / 桌面小组件 / 快捷设置磁贴]
        ↓
[录音: 16kHz Mono 16-bit PCM]
        ↓
[端侧 ASR: Sherpa-ONNX + SenseVoice-Small INT8]
        ↓
[端侧语义解析: llama.cpp + MiniCPM5-2B Q4_K_M + ChatML（关闭思考）+ 日期对照表 + GBNF JSON]
        ↓
[半屏确认单]
        ↓
[Room SQLite]
        ↓
[时间线 / 统计图 / CSV 导出 / WebDAV 备份]
```

语音识别后的自然语言，以及键盘输入的记账语句，全部交给端侧 MiniCPM5-2B 按 GBNF 约束解析。日期对照表只作为提示词上下文，不再用本地正则抢答或兜底。若尚未下载 MiniCPM5-2B，会提示前往「设置 → 端侧 AI 模型」下载；手动填表记账不受影响。

## 工程结构

```
app/src/main/java/com/yimi/ledger/
  audio/          AudioRecord 采集与振幅流
  asr/            AsrEngine + SherpaOnnxAsrEngine
  nlp/            MiniCPM 提示词、GBNF、JSON 解析、日期对照表、账户识别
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

默认打出瘦身 APK，无需提前下载 1.8GB 权重。

1. 安装 Android Studio Ladybug 或更新版本，并安装 SDK 35、NDK、CMake。
2. 打开本仓库根目录，等待 Gradle Sync。
3. 连接真机（推荐 arm64），运行 `app`。
4. 打开「设置 → 端侧 AI 模型」，从魔搭社区下载 SenseVoice 与 MiniCPM5-2B。下载完成后即可离线语音记账。

命令行：

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Debug APK 输出：`app/build/outputs/apk/debug/app-debug.apk`

Debug 包使用仓库内固定开发签名 `app/signing/xiajie-dev.jks`（alias `xiajie`）。这是方便真机覆盖升级的开发证书，不是应用商店发布证书。只要签名不变，后续 `v1.0.2`、`v1.0.3` 都可以直接覆盖安装，已下载到 `files/models/` 的 SenseVoice 与 MiniCPM5-2B 会保留，无需重新下载。

也可直接从 [GitHub Releases](https://github.com/dota2015/offline-voice-bookkeeping/releases) 下载已编译的瘦身 APK（约 60 MB，不含模型权重）。安装后在 App 内从魔搭社区下载 SenseVoice 与 MiniCPM5-2B。

发布新版本时打 tag 并推送，GitHub Actions 会自动测试、编译并把 APK 发到 Releases：

```bash
git tag -a v1.0.1 -m "v1.0.1"
git push origin v1.0.1
```

也可在仓库 Actions 页面手动运行 `Release APK`，输入版本号并选择是否发布。

如需打离线整包（把权重放进 APK assets），再执行：

```bash
bash scripts/fetch_models.sh
# 或
./gradlew fetchBundledModels
./gradlew :app:assembleDebug
```

`scripts/fetch_models.sh` 默认从魔搭社区拉取单文件，失败时回退 Hugging Face / GitHub Releases。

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

默认瘦身包不会把下列文件打进 APK。若已运行 `scripts/fetch_models.sh` 打离线整包，它们会以 **不压缩** 方式进入 assets，首次启动再解压到 `filesDir/models/`：

```
assets/models/asr/model.int8.onnx
assets/models/asr/tokens.txt
assets/models/llm/MiniCPM5-2B-Q4_K_M.gguf
```

已解压且大小匹配时会跳过。模型页对内置模型显示「已内置就绪」。瘦身包则显示「未下载」，由用户在 App 内下载。未下载 SenseVoice 或 MiniCPM5-2B 时，语音和自然语言解析会提示并跳转下载页；手动填表记账仍可用。

如需升级 AAR：从 [sherpa-onnx Releases](https://github.com/k2-fsa/sherpa-onnx/releases) 下载新的 `sherpa-onnx-*.aar`，替换 `app/libs/` 中的文件，并同步修改 `SherpaOnnxAsrEngine` 所调用的 Kotlin API。

## 下载或 adb push 模型

默认流程是安装瘦身 APK 后，在 App 内从魔搭社区下载。`app/src/main/assets/models/` 已被 `.gitignore` 忽略，避免把大文件写入 Git 历史。

### 应用内下载（默认）

打开「设置 → 端侧 AI 模型」：

- SenseVoice-Small INT8（约 228MB）
- MiniCPM5-2B (Q4_K_M)（约 1.56GB）

支持一键下载全部、实时进度（已下载 / 总大小、百分比、速率）、暂停后续传、失败重试、删除重下。下载写入 `.part` 临时文件，校验大小与 SHA-256 后原子重命名。主源为魔搭社区，失败时自动切换 Hugging Face；SenseVoice 还可回退 GitHub Releases 压缩包。

实测直连（HTTP 200，支持 `Range` / `Accept-Ranges: bytes`）：

```bash
# MiniCPM5-2B Q4_K_M，Content-Range 总大小 1561318368
# SHA-256: ec2d5801640099e97d8d7e8003ad4d81f336e757811f03a26173dddf386602fd
curl -I -L "https://www.modelscope.cn/models/OpenBMB/MiniCPM5-2B-GGUF/resolve/master/MiniCPM5-2B-Q4_K_M.gguf"

# SenseVoice-Small INT8 单文件，避免手机端解压 tar.bz2
curl -I -L "https://www.modelscope.cn/models/poloniumrock/SenseVoiceSmallOnnx/resolve/master/model.int8.onnx"
curl -I -L "https://www.modelscope.cn/models/poloniumrock/SenseVoiceSmallOnnx/resolve/master/tokens.txt"
```

备用源：

```bash
# MiniCPM Hugging Face
wget https://huggingface.co/openbmb/MiniCPM5-2B-GGUF/resolve/main/MiniCPM5-2B-Q4_K_M.gguf

# SenseVoice GitHub Releases 压缩包
wget https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2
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

然后重启应用，在「设置 → 端侧 AI 模型」确认状态为已就绪。

## 使用说明

1. 首页按住中央「按住说话」，松开后识别并弹出确认单。
2. 也可在底部输入：`昨天打车25，今天买咖啡18`，点「解析」。
3. 确认单支持改金额、收支、分类、日期、备注，可一次保存多笔。
4. 桌面添加「霞姐记账」小组件，或在快捷设置中打开「霞姐记账」磁贴，进入轻量 `QuickVoiceActivity`。
5. 统计页查看分类环形图、收支趋势和排行。
6. 设置中导出 UTF-8 BOM CSV（Excel 友好），或配置坚果云 WebDAV：`https://dav.jianguoyun.com/dav/`。
7. 支付通知监听默认关闭；开启后需授予系统「通知使用权」，仅弹出确认，不会自动入账。
8. 首次安装瘦身包后，先在「设置 → 端侧 AI 模型」从魔搭社区下载权重；下载完成后语音与解析都在本机完成。

## 单元测试覆盖

- `DateReferenceBuilder`
- `TransactionJsonParser`（多笔 JSON、残缺恢复、剥离 `<think>`）
- `BookkeepingPrompt`（ChatML + 关闭思考模式）
- `GbnfGrammar`（约束 MiniCPM 只输出记账 JSON）
- `AccountResolver`（口述账户与转账识别）
- `DateReferenceBuilder`（今天/昨天/上周等日期对照表）
- `ModelLifecycleManager`（预加载 + 30 秒卸载）
- `CsvExporter`
- `PaymentNotificationParser`
- `BundledModelInstaller`（内置资源检测、按大小跳过、尺寸变化后重新解压）
- `ModelDownloader`（断点续传、主源失败切换备用源、SHA-256 校验、暂停保留 `.part`）
- `ModelDownloadStatus`（未下载 / 下载中 / 暂停 / 失败 / 已就绪状态机）

## 隐私

账本、录音与模型推理均在本机完成。模型下载仅在用户主动点击时访问魔搭社区或备用源。WebDAV 仅在你填写服务器并主动备份/开启定期备份时才会联网。
