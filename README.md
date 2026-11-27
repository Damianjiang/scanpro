<p align="center">
  <img src="docs/images/icon.png" width="96" height="96" alt="扫描王 ScanPro">
</p>

<h1 align="center">扫描王 ScanPro</h1>

<p align="center">开源、完全免费：Android 本地文档扫描，拍照、自动找边、滤镜、中文 OCR、PDF / Word 导出。</p>

<p align="center">
  <a href="https://github.com/Damianjiang/scanpro/releases/latest"><img src="https://img.shields.io/github/v/release/Damianjiang/scanpro?style=flat-square&color=0B6B3A&label=release" alt="Release"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-0B6B3A?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Compose">
  <img src="https://img.shields.io/badge/OpenCV-4.10-5C3EE8?style=flat-square&logo=opencv&logoColor=white" alt="OpenCV">
  <img src="https://img.shields.io/badge/license-MIT-0B6B3A?style=flat-square" alt="MIT">
  <img src="https://img.shields.io/github/stars/Damianjiang/scanpro?style=flat-square&color=0B6B3A" alt="Stars">
</p>

<p align="center">
  <img src="docs/images/banner.png" alt="ScanPro 扫描王">
</p>

> 不登录、不上传文件。除检查更新和下载新版 APK 外，扫描、识别和导出都在手机本地完成。

## 功能

- 拍照、连拍、相册多选、文件导入、PDF 导入、系统分享导入
- OpenCV 自动找纸边，四角拖动微调，透视拉直
- 所有查看大图的界面支持双指缩放和拖动：裁边、滤镜预览、页面查看、批量预览
- 8 种图像模式：原图、智能高清、去阴影、黑白、灰度、增强色彩、省墨、试卷清晰
- 去手写不再使用自动算法，直接从页面查看、批量检查或滤镜页进入擦除画板，单指用白色覆盖笔迹，适合把写过的试卷重新打印
- 擦除画板支持双指缩放、移动模式、笔刷大小、撤销和保存；只覆盖笔迹，不做纸面融合
- 深色模式：设置里可选跟随系统、浅色、深色，所有页面和卡片都跟随主题切换
- 启动时自动检查 GitHub 最新 Release，自动读取标签版本号并比较；内置 10 个 GitHub 加速节点，先测通再选择下载
- 更新弹窗显示更新日志，可直接下载并调起系统安装器，也可选择前往 GitHub 下载
- 更新安装包会校验包名、版本号、签名和 SHA256，加速节点拿到的包也不能冒充
- 多页文档：排序、旋转、重命名、删除、合并
- ML Kit 中文离线 OCR：复制、分享、导出 TXT
- 导出 PDF / JPG / PNG / 长图 / TXT / Word，支持试卷重排
- 扫描、识别、导出和文档原图保存在本机；网络权限只用于检查更新和下载新版 APK

## 下载

到 [Releases](https://github.com/Damianjiang/scanpro/releases/latest) 下载 APK。资产文件名里的版本号以 Release 页面为准。

| 架构 | 适用设备 | 文件 |
| --- | --- | --- |
| arm64-v8a | 大多数 Android 手机 | `ScanPro-<版本>-arm64-v8a.apk` |
| armeabi-v7a | 较老的 32 位设备 | `ScanPro-<版本>-armeabi-v7a.apk` |

最低 Android 8.0（API 26）。Release 使用调试签名，适合直接侧载；自行构建时请在 `app/build.gradle.kts` 中配置自己的签名。

## 预览

<table>
  <tr>
    <td align="center"><img src="docs/images/preview-scan.png" width="220" alt="页面查看与滤镜"><br><sub>页面查看 / 滤镜</sub></td>
    <td align="center"><img src="docs/images/preview-ocr.png" width="220" alt="中文离线 OCR"><br><sub>中文离线 OCR</sub></td>
    <td align="center"><img src="docs/images/preview-export.png" width="220" alt="PDF 导出"><br><sub>PDF 导出</sub></td>
    <td align="center"><img src="docs/images/preview-settings.png" width="220" alt="设置"><br><sub>设置</sub></td>
  </tr>
</table>

## 构建

需要 JDK 17、Android SDK 35。

```bash
./gradlew :app:assembleDebug
```

只打某个 ABI：

```bash
./gradlew :app:assembleRelease -PscanproAbis=arm64-v8a
```

Windows 用 `gradlew.bat`。本地 SDK 路径写在 `local.properties`，这个文件不会上传。

## 技术栈

- [Kotlin 2.0](https://kotlinlang.org/)
- [Jetpack Compose](https://developer.android.com/compose) + Material 3
- [CameraX](https://developer.android.com/media/camera/camerax)
- [OpenCV 4.10](https://github.com/opencv/opencv)
- [ML Kit 中文 OCR](https://developers.google.com/ml-kit/vision/text-recognition/v2)
- [Coil](https://github.com/coil-kt/coil)

这些技术栈链接、组件说明和署名信息是项目文档的一部分，再分发时不要删除。

## 开源与署名

本项目是开源软件，所有功能免费，没有付费、订阅或内购。

- 作者：Damianjiang
- 仓库：https://github.com/Damianjiang/scanpro
- 许可证：MIT，见 [LICENSE](LICENSE) 和 [NOTICE](NOTICE)

再分发、修改或衍生版本必须保留 App“关于”页中的开发者署名、仓库地址、MIT 许可证全文，以及技术栈和第三方组件的名称、许可证与来源链接，不得删除或隐藏。

## 许可

[MIT](LICENSE)
