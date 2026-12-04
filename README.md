<p align="center">
  <strong>English</strong> · <a href="README.ru.md">Русский</a> · <a href="README.zh-CN.md">简体中文</a>
</p>

<h1 align="center">DSChat: Bring Your Own Key Edition</h1>

<p align="center">
  An Android chat app for DeepSeek using your own API key.
</p>

<p align="center">
  <a href="https://github.com/goncharovpavel/dschat-bring-your-own-key-edition/releases/latest"><strong>Download APK from the latest release</strong></a>
</p>

## What you can do

| Feature | How it works |
| --- | --- |
| **Flash and Pro** | Switch models and adjust reasoning effort within a chat. |
| **Web search** | Enable web search in Flash settings, then turn it on in the chat. Open source links when DeepSeek returns them. |
| **Images** | Attach photos or screenshots to a Flash message. Check the thumbnail before sending. |
| **Replies and history** | Read streamed replies with Markdown formatting, search your saved chats, and switch between versions of a reply. |
| **Chat context** | Set the context budget and see where the history sent to DeepSeek begins. Older messages stay in the local chat. Set a system prompt in the provider settings. |
| **App language** | Follow the system language or choose English or Russian in Settings. |
| **Reply details and costs** | See the model, reasoning effort and token cache stats when available. View estimated API costs per reply, per chat and across DeepSeek requests on this device. |

## Getting started

1. On Android 12 or newer, install the APK from the release’s **Assets** section.
2. Create an API key in the [DeepSeek Platform](https://platform.deepseek.com/api_keys).
3. Open the app, select **DeepSeek**, and enter your key. The same key works with Flash and Pro.

DeepSeek bills API usage to your account. The app estimates costs from the token usage reported by the API.

## Data and privacy

The app keeps chat history on your device and encrypts the API key using Android Keystore. When you send a message, the app sends it to DeepSeek along with the history included in the request and any image attachments selected for that request.

## Build from source

With JDK 17 and Android SDK Platform 37 installed, run this command from the repository root.

```sh
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Project and license

Report bugs in [DSChat Issues](https://github.com/goncharovpavel/dschat-bring-your-own-key-edition/issues). Send feedback or suggestions on [Telegram](https://t.me/pavel_goncharov).

See the [release checklist](docs/release.md) for building and validating a release APK.

Based on [GPT Mobile](https://github.com/Taewan-P/gpt_mobile) and distributed under the [GNU GPL v3](LICENSE). [F-Droid icon license](https://gitlab.com/fdroid/artwork/-/blob/master/fdroid-logo-2015/README.md).
