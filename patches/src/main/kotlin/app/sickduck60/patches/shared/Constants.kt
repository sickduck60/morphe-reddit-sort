package app.sickduck60.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi

internal val COMPATIBILITY_REDDIT = Compatibility(
    name = "Reddit",
    packageName = "com.reddit.frontpage",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0xFF4500,
    targets = listOf(
        AppTarget(
            version = "2026.40.0",
            minSdk = 29,
            versionCodes = mapOf(
                SupportedAbi.ARM64_V8A to 2640011,
            ),
        ),
    ),
)
