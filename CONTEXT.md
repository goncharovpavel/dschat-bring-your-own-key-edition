# DSChat: Bring Your Own Key Edition

Android chat for DeepSeek Flash and Pro. The app builds on GPT Mobile and retains its multi-provider and on-device inference architecture. Platforms are user-defined profiles (`PlatformV2`) dispatched through provider adapters.

## Language

### Platforms & chat

**Platform**:
A user-defined provider profile (name, credentials, model, sampling config) that can answer chats. Identified by UUID; typed by a ClientType.
_Avoid_: Provider, service, API (when referring to the profile)

**ClientType**:
The protocol family a Platform speaks (for example, OpenAI, Anthropic, Google, and on-device LiteRT-LM). Determines which adapter handles the chat. DeepSeek uses the OpenAI-compatible protocol.

**Local Platform**:
A Platform whose ClientType is LiteRT-LM: it answers chats by running a Local Model on-device instead of calling a remote API.
_Avoid_: Offline mode, local chat

**Accelerator**:
The hardware backend a Local Platform runs inference on: CPU, GPU, or NPU. Chosen per profile; each Catalog entry declares which ones the model supports.
_Avoid_: Backend (ambiguous with server backends)

### Local inference

**Model Catalog**:
The remotely hosted list of models available for download (name, download URL, size, requirements, defaults). The remote source is the upstream GPT Mobile repository. The app also bundles a catalog.
_Avoid_: Allowlist, model list, registry

**Local Model**:
A model artifact (.litertlm file) downloaded to the device, with a lifecycle (not downloaded, downloading, ready, deleted). Referenced by Platforms; owned by the model-management domain, so profiles share it and deleting a profile never deletes the file.
_Avoid_: Model (alone, when the artifact is meant), model file

**Gated Model**:
A Catalog model whose download requires the user to accept a license on Hugging Face and authenticate via HF OAuth.

**Serving**:
Running inference inside the app for its chats. This includes loading a local model, keeping it warm, streaming tokens, and unloading it.
_Avoid_: Hosting, server, API endpoint
