# Reddit Media Sort Patches

Morphe patches for official Reddit (`com.reddit.frontpage`), adding a native **Media type** sort/filter dropdown (`Videos`, `GIFs`, `Albums`, `Images`) to Search -> Media results.

## ❓ About

Adds a media type selector chip next to Relevance and Time Range in Reddit Search -> Media (`v2026.40.0`), supporting both **Filter** mode (requests `post_types` from Reddit and filters non-matching grid items) and **Reorder** mode (floats matching media items to the top).

### How to use these patches

Click the button below, or manually add this repo url to Morphe Manager: https://github.com/sickduck60/morphe-reddit-sort

<a href="https://morphe.software/add-source?github=sickduck60/morphe-reddit-sort">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

## 🩹 Patches list

<!-- PATCHES_START -->
> **[v1.0.0-dev.1](https://github.com/sickduck60/morphe-reddit-sort/releases/tag/v1.0.0-dev.1)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`dev`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**1 patch** across **1 app**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**Reddit**](PATCHES.md#reddit-comredditfrontpage) | 1 | `2026.40.0` | [`com.reddit.frontpage`](https://play.google.com/store/apps/details?id=com.reddit.frontpage) |
<!-- PATCHES_END -->

### 🛠️ Building locally

- Run `./gradlew buildAndroid`
- The built patches .mpp file is found in `patches/build/libs/patches-*.mpp`
- Patch the mpp file using [Morphe-Desktop](https://github.com/MorpheApp/morphe-desktop)
  like any other patch bundle.

See the [Morphe documentation](https://github.com/MorpheApp/morphe-documentation) for more information.

## 📜 License

Reddit Media Sort Patches are licensed under the [GNU General Public License v3.0](LICENSE)
