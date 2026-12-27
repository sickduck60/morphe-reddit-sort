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
  - **`filter` (default, recommended)**: Sets server-side `post_types` filtering and filters both the **Search -> Media** grid and **full-screen horizontal swipe viewer** client-side (covering global search and subreddit searches without keywords, preventing fallback to unfiltered recommended posts, and scanning past empty filtered pages automatically).
  - **`reorder` *(deprecated)***: Moves matching media posts to the top while preserving non-matching results below. Deprecated because Reddit's Media tab ranks video posts heavily, leaving non-matching posts visible right beneath top matches.

### How to use these patches

Click the button below, or manually add this repo URL to Morphe Manager: `https://github.com/sickduck60/morphe-reddit-sort`

<a href="https://morphe.software/add-source?github=sickduck60/morphe-reddit-sort">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

*(Works standalone or alongside official **Morphe Patches** in Morphe Manager. Enable **pre-releases** in Morphe Manager patch sources to receive `dev` branch builds before they are merged to `main`.)*

## 🩹 Patches list

<!-- PATCHES_START -->
> **[v1.0.4](https://github.com/sickduck60/morphe-reddit-sort/releases/tag/v1.0.4)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`main`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**1 patch** across **1 app**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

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
