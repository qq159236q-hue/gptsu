# gptsu（KernelSU 自定义分支）说明

本分支基于官方 `tiann/KernelSU` 修改，包含以下改动：

1. **自定义包名与应用名**（同步修改管理器、`ksud` 和 `kernel/Kbuild` 三处默认值）：
   - 默认包名：`me.custom.kernelsu`（可在云端编译时自由修改）
   - 默认应用名：`gptsu`（可在云端编译时自由修改）
   - 保持内部代码 `namespace = "me.weishu.kernelsu"` 不变，确保 AIDL / JNI / `FileProvider`（已使用 `${applicationId}.fileprovider`）和原有全部功能正常。

2. **自定义主题壁纸功能**（同时支持 Material 和 Miuix 两套界面）：
   - 入口：**设置 → 主题设置 → 自定义壁纸**
   - 使用系统相册选择器（无需额外存储权限），选中照片后自动压缩并修正 EXIF 方向保存到应用私有目录，重启不丢失
   - 支持 **启用/关闭壁纸**、**壁纸不透明度（10%–100%）**、**遮罩浓度（0%–85%，保护文字可读性）** 和 **一键恢复默认**

3. **一键云端编译匹配 APK（含配套 `kernelsu.ko`）**：
   - 由于改了包名和签名，APK 里内置的 `kernelsu.ko` 必须用**相同的包名和签名哈希**编译，修补 `init_boot.img` 刷入后才能正常识别为 Root 管理器。
   - 已添加工作流：`.github/workflows/build-custom-apk.yml`

## 获取可安装的 APK 步骤

1. 将本目录推送到你自己的 GitHub 仓库（私有/公开均可）。
2. 打开仓库页面 → **Actions** → 左侧选择 **Build Custom KernelSU APK** → 点击 **Run workflow**。
3. 可直接保留默认包名 `me.custom.kernelsu` 和应用名 `gptsu`，也可以填入你喜欢的名字，然后点击运行。
4. 等待编译完成后，在运行结果的 **Artifacts** 中下载 **`gptsu-APK`**（解压即得最终 APK）。
   - 如果你未配置签名 Secrets，工作流会自动生成一套签名并保存到 `custom-signing-key` 产物中；以后如果想覆盖升级且不重刷 `init_boot`，建议把该签名保存为仓库 Secrets（`KEYSTORE`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`）。
5. 手机安装下载好的 APK → 打开管理器 → 选择你的原厂 `init_boot.img` 进行修补 → 刷入修补后的镜像重启即可。
