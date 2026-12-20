package com.example.model

data class RootManagerTool(
    val id: String,
    val name: String,
    val packageName: String,
    val roleBn: String,
    val officialUrl: String?,
    val isInstalled: Boolean = false,
    val versionName: String = ""
)

object RootManagerCatalog {
    val knownManagers: List<RootManagerTool> = listOf(
        RootManagerTool(
            id = "shizuku",
            name = "Shizuku",
            packageName = "moe.shizuku.privileged.api",
            roleBn = "ADB / Root প্রিভিলেজ ব্রিজ ও কমান্ড কনসোল",
            officialUrl = "https://github.com/RikkaApps/Shizuku"
        ),
        RootManagerTool(
            id = "magisk",
            name = "Magisk",
            packageName = "com.topjohnwu.magisk",
            roleBn = "মডিউল, DenyList ও রুট অনুমতি ব্যবস্থাপনা",
            officialUrl = "https://github.com/topjohnwu/Magisk"
        ),
        RootManagerTool(
            id = "kernelsu",
            name = "KernelSU",
            packageName = "me.weishu.kernelsu",
            roleBn = "কার্নেল-স্তরের রুট ও মডিউল ম্যানেজার",
            officialUrl = "https://github.com/tiann/KernelSU"
        ),
        RootManagerTool(
            id = "apatch",
            name = "APatch",
            packageName = "me.bmax.apatch",
            roleBn = "কার্নেল প্যাচভিত্তিক রুট ও সুপারকি ম্যানেজার",
            officialUrl = "https://github.com/bmax121/APatch"
        ),
        RootManagerTool(
            id = "supersu",
            name = "SuperSU",
            packageName = "eu.chainfire.supersu",
            roleBn = "পুরাতন ডিভাইসের জন্য ক্লাসিক রুট ম্যানেজার",
            officialUrl = null
        )
    )
}
