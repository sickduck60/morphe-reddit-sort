# Reddit Media Sort Patches

Morphe patches for official Reddit (`com.reddit.frontpage`), adding a native **Media type** sort/filter dropdown (`Videos`, `GIFs`, `Albums`, `Images`) to **Search -> Media** results.

## ❓ About

Adds a **Media type** dropdown chip next to **Relevance** and **Time Range** in Reddit **Search -> Media**, targeting official Reddit **`v2026.40.0`** (`APKM`, `arm64-v8a`, `minSdk 29`).

### Patch: `Media type sort`

- **Dropdown Options**:
  - **All media**: Default unfiltered results.
  - **Videos**: Video posts (`hosted:video`, `rich:video`, Reddit video, `.mp4`/`.webm`).
  - **GIFs**: Animated GIF posts (`isGif`, `.gif`/`.gifv`, animated preview variants).
  - **Albums**: Gallery and multi-image posts (`PostGallery`).
  - **Images**: Single static image posts.
- **Patch Option (`sortMode`)**:
  - **`filter` (default)**: Sends Reddit's `post_types` GraphQL filter parameter on the Media tab and filters returned grid items client-side so only matching media posts appear.
  - **`reorder`**: Leaves `post_types` unset and moves matching media posts to the top of each page while preserving non-matching results below.

### How to use these patches

Click the button below, or manually add this repo URL to Morphe Manager: `https://github.com/sickduck60/morphe-reddit-sort`

<a href="https://morphe.software/add-source?github=sickduck60/morphe-reddit-sort">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

*(Enable **pre-releases** in Morphe Manager patch sources to receive `dev` branch builds before they are merged to `main`.)*

## 🩹 Patches list

<!-- PATCHES_START -->
> **[v1.0.1-dev.1](https://github.com/sickduck60/morphe-reddit-sort/releases/tag/v1.0.1-dev.1)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`dev`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**1 patch** across **1 app**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**Reddit**](PATCHES.md#reddit-comredditfrontpage) | 1 | `2026.40.0` | [`com.reddit.frontpage`](https://play.google.com/store/apps/details?id=com.reddit.frontpage) |
<!-- PATCHES_END -->

### 🛠️ Building locally

- Run `./gradlew :patches:buildAndroid` (with `ANDROID_HOME` configured)
- The built bundle is generated at `patches/build/libs/patches-*.mpp`
- Apply the `.mpp` bundle to `com.reddit.frontpage` `v2026.40.0` (`.apkm`) using [Morphe-Desktop](https://github.com/MorpheApp/morphe-desktop) or Morphe Manager.

See the [Morphe documentation](https://github.com/MorpheApp/morphe-documentation) for more information.

## 📜 License

Reddit Media Sort Patches are licensed under the [GNU General Public License v3.0](LICENSE)
