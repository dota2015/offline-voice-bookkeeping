<div align="center">

# 霞姐AI记账

**说一句大白话，3 秒记好一笔账 · 零注册 · 零广告 · 离线也能用的私人 AI 记账本**

[![Latest Release](https://img.shields.io/github/v/release/dota2015/offline-voice-bookkeeping?label=最新版本&color=E5484D)](https://github.com/dota2015/offline-voice-bookkeeping/releases/latest)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![100% Offline](https://img.shields.io/badge/核心体验-纯本地离线-111827)

[下载最新安装包](https://github.com/dota2015/offline-voice-bookkeeping/releases/latest) · [三步快速上手](#三步快速上手) · [模型怎么选](#三款端侧模型怎么选) · [隐私与安全](#隐私与数据完全归你所有)

</div>

<br />

<div align="center">
<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/home.jpg" alt="首页明细与语音记账" width="240" /><br />
      <sub><b>首页明细 · 一句话语音记账</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/stats.jpg" alt="多维度收支统计" width="240" /><br />
      <sub><b>多维统计 · 分类与对象一目了然</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/assets.jpg" alt="资产与信用账户管理" width="240" /><br />
      <sub><b>资产总览 · 资金与信用账户清晰管理</b></sub>
    </td>
  </tr>
</table>
</div>

---

## 为什么做「霞姐AI记账」？

很多记账软件要么点五六步才记完一笔，要么必须注册登录、把全家收支传到别人的服务器，还夹杂理财推广。

**霞姐AI记账**把事情做回最简单：**按住说话，说完自动填好日期、金额、分类、给谁花的，看一眼点保存就行。** 语音识别、AI 理解和账本存储全部在你的手机本地完成，不联网照样用，没有账号体系，也没有广告。

---

## 像聊天一样记账

你不需要按固定格式念词，怎么顺口怎么说：

| 你说的话 | 自动识别结果 |
|---|---|
| 「昨天儿子买玩具 35」 | 昨天 · 支出 ¥35 · **母婴亲子 / 童装玩具** · 对象：**儿子** |
| 「前天买菜花了 68」 | 前天 · 支出 ¥68 · **餐饮 / 食材买菜** · 对象：自己 |
| 「昨天打车 25，今天买咖啡 18」 | 自动拆成 **2 笔**，分别归入交通与餐饮并填好对应日期 |
| 「发工资 8500」 | 今天 · 收入 ¥8500 · **工资** |
| 「支付宝转微信 500」 | 今天 · 转账 ¥500 · **账户互转** |

- **边说边出字，不再干等**：说话过程中实时预览识别文字，松手立刻展示识别原文与解析进度，听错随时点「取消」。
- **三种顺手记法**：首页按住说话、打字一句话解析、手动填表记账；也支持在桌面添加**小组件**或在下拉控制中心放一个**快捷开关**，出门随手记一笔。
- **确认再入账**：AI 解析完先弹出半屏确认单，金额、分类、日期、对象、账户都能一键微调，确认后才写入账本。

---

## 一本够用多年的家庭账本

- **明细 + 日历双视图**：按天看清花销，支持搜索备注与原文、左滑删除、点开补录修改。
- **按「给谁花」记清楚**：内置「自己、儿子、女儿、妈妈、爸爸」等使用对象与两级细分类，支持完全自定义，家里每人花了多少一目了然。
- **多维度统计**：按月 / 按年切换，从**一级分类、二级分类、使用对象**三个视角查看消费构成与收支趋势。
- **资产与日常管理**：多账本、多账户与互转、月度预算提醒、周期固定账单、多币种汇率换算、报销标记、拍照/相册附小票。
- **可选支付通知辅助**（默认关闭）：开启后可识别微信 / 支付宝支付通知，只生成待确认草稿，绝不偷偷自动入账。

---

## 三款端侧模型怎么选？

App 安装包本身很轻量（不含大模型文件），装好后在 **「设置 → 端侧 AI 模型」** 里从魔搭社区一键下载语音模型和一款对话模型（支持断点续传），下完后日常记账 **100% 离线**。

| 模型 | 大小 | 特点 | 适合谁 |
|---|---:|---|---|
| **MiniCPM5-2B**（推荐） | 约 1.56 GB | 准确度高，连续记账响应快，综合最稳 | **绝大多数手机首选** |
| **Gemma 4 E2B**（高准确） | 约 2.9 GB | 复杂口语与细分类理解最强 | 大内存 / 旗舰机型 |
| **Qwen3.5 0.8B**（轻量） | 约 0.6 GB | 体积小、下载快、省内存 | 存储紧张或较老机型 |

> **不想在手机里放本地模型？**
> 也可以在 **「设置 → 云端大模型」** 切换到云端模式，填入你自己的 OpenAI 兼容接口地址、API Key 和模型名即可使用，并支持就地「测试解析」。

---

## 隐私与数据，完全归你所有

- **零注册、零登录、零广告**：装上就能用，账本只存在你自己的手机里。
- **启动解锁（跟随手机锁屏）**：默认开启。冷启动或切到后台离开超过 1 分钟再回来时，自动调用手机指纹 / 人脸或锁屏密码验证；如果你的手机本身没设锁屏，会自动跳过不打扰。可在「设置 → 安全与隐私」随时开关。
- **随时带走你的数据**：支持一键导出 **CSV 表格**（Excel 直接打开不乱码）、完整 **JSON 备份与恢复**，以及配置 **WebDAV（如坚果云）** 定期自动备份。

---

## 三步快速上手

1. **下载安装**：前往 [GitHub Releases](https://github.com/dota2015/offline-voice-bookkeeping/releases/latest) 下载最新的 `offline-voice-bookkeeping-*.apk` 并安装（支持 Android 8.0 及以上；老版本直接覆盖安装，已下载的模型和账本都会保留）。
2. **准备模型**：打开「设置 → 端侧 AI 模型」，下载语音识别模型和推荐的 **MiniCPM5-2B**（或配置云端大模型）。
3. **开始记账**：回到首页，按住底部红色 **「按住说话」** 按钮说一句「今天午饭 28」，看一眼确认单点保存就完成了。

---

<details>
<summary><b>开发者：从源码构建与测试</b></summary>

- 环境要求：JDK 17、Android SDK 35、NDK 27、CMake 3.22.1（`minSdk 26` / `targetSdk 35`）。
- 技术栈：Kotlin、Jetpack Compose (Material 3)、Room、DataStore、WorkManager、Glance、AndroidX Biometric、Sherpa-ONNX（SenseVoice-Small INT8）、`llama.cpp` JNI（GBNF 约束解码 + KV 前缀缓存复用）。

```bash
# 运行全部单元测试与 UI 测试
./gradlew :app:testDebugUnitTest

# 拉取固定版本 llama.cpp（NDK 构建原生推理库所需）
bash scripts/fetch_llama_cpp.sh

# 构建瘦身 Debug APK（输出：app/build/outputs/apk/debug/app-debug.apk）
./gradlew :app:assembleDebug

# 可选：打内置模型权重的离线整包
./gradlew fetchBundledModels
./gradlew :app:assembleDebug
```

- 仓库内置开发签名 `app/signing/xiajie-dev.jks`，便于真机覆盖安装测试。
- 推送 `v*` 标签会自动触发 [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml) 编译真实 `llama.cpp` 并发布 Release APK 与 `.sha256` 校验文件。

</details>
