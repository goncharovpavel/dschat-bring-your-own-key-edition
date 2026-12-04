<p align="center">
  <a href="README.md">English</a> · <a href="README.ru.md">Русский</a> · <strong>简体中文</strong>
</p>

<h1 align="center">DSChat: Bring Your Own Key Edition</h1>

<p align="center">
  使用你自己的 API 密钥，在 Android 上与 DeepSeek 对话。
</p>

<p align="center">
  <a href="https://github.com/goncharovpavel/dschat-bring-your-own-key-edition/releases/latest"><strong>下载最新版本的 APK</strong></a>
</p>

## 功能

| 功能 | 使用方式 |
| --- | --- |
| **Flash 和 Pro** | 在同一个对话中切换模型，调整推理强度。 |
| **联网搜索** | 先在 Flash 设置中允许联网搜索，再在对话中开启。DeepSeek 返回来源链接时，可在回复中打开。 |
| **图片** | 向 Flash 发送照片或截图，发送前可以查看缩略图。 |
| **回复与历史记录** | 实时阅读支持 Markdown 格式的回复，搜索已保存的对话，并切换同一条回复的不同版本。 |
| **对话上下文** | 设置上下文预算，并查看从哪条消息开始的对话历史会随请求发送。更早的消息仍保存在本机。系统提示词可在服务商设置中配置。 |
| **应用语言** | 在设置中选择跟随系统、英语或俄语。 |
| **回复详情和费用** | 查看模型、推理强度和可用的 token 缓存统计。可以按单条回复、单个对话和本设备上的全部 DeepSeek 请求查看费用估算。 |

## 快速开始

1. 在 Android 12 或更高版本的设备上安装发布页面 **Assets** 区域中的 APK。
2. 在 [DeepSeek 开放平台](https://platform.deepseek.com/api_keys)创建 API 密钥。
3. 打开应用，选择 **DeepSeek** 并输入密钥。Flash 和 Pro 共用同一个密钥。

DeepSeek 会按 API 用量向你的账户计费。应用根据 API 返回的 token 用量估算费用。

## 数据与隐私

应用将聊天记录保存在设备上，并使用 Android Keystore 加密 API 密钥。发送消息时，DeepSeek 会收到该消息、本次请求包含的对话历史，以及随请求发送的图片附件。

## 从源码构建

安装 JDK 17 和 Android SDK Platform 37 后，在仓库根目录运行以下命令。

```sh
./gradlew :app:assembleDebug
```

生成的调试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

## 项目与许可证

请在 [DSChat 的 GitHub Issues](https://github.com/goncharovpavel/dschat-bring-your-own-key-edition/issues) 中报告缺陷，也可通过 [Telegram](https://t.me/pavel_goncharov) 提交反馈或建议。

正式版 APK 的构建和验证步骤见[发布清单](docs/release.md)（英文）。

本应用基于 [GPT Mobile](https://github.com/Taewan-P/gpt_mobile)，使用 [GNU GPL v3](LICENSE) 许可证发布。[F-Droid 图标许可证](https://gitlab.com/fdroid/artwork/-/blob/master/fdroid-logo-2015/README.md)。
