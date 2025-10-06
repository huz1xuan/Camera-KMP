# Camera Android SDK 集成指南

## 概述

这是一个基于 Kotlin Multiplatform 的 Camera 模块，专门为 Android 平台提供完整的相机功能。该模块可以轻松集成到其他 Android 项目中，提供拍照、录像和权限管理等功能。

## 功能特性

### 🎯 核心功能
- **高质量拍照**: 支持自动对焦、闪光灯控制、前后摄像头切换
- **视频录制**: 支持 HD 质量录像，带音频录制
- **实时预览**: 流畅的相机预览，支持手势缩放 (1x-10x)
- **权限管理**: 完整的相机和音频权限处理流程

### 🎨 用户体验
- **直观的UI**: 仿系统相机的操作界面
- **实时反馈**: 录像时长显示、操作状态提示
- **手势支持**: 双指缩放、点击对焦
- **状态管理**: 完整的拍照/录像状态管理

## SDK 架构

```
Camera-SDK/
├── core/                           # 核心相机功能
│   ├── CameraView.kt              # 通用相机接口定义
│   └── CameraView.android.kt      # Android 具体实现
├── permissions/                    # 权限管理
│   ├── CameraPermissionScreen.kt  # 权限请求界面
│   └── CameraPermissionViewModel.kt # 权限逻辑处理
└── ui/                            # UI 组件
    └── CameraScreen.kt            # 完整相机界面
```

## 集成步骤

### 1. 添加依赖

在目标项目的 `build.gradle.kts` 中添加以下依赖：

```kotlin
dependencies {
    // Compose 基础
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui-tooling-preview:1.6.7")
    
    // CameraX 核心库
    implementation("androidx.camera:camera-core:1.3.3")
    implementation("androidx.camera:camera-camera2:1.3.3")
    implementation("androidx.camera:camera-lifecycle:1.3.3")
    implementation("androidx.camera:camera-view:1.3.3")
    implementation("androidx.camera:camera-video:1.3.3")
    implementation("androidx.camera:camera-extensions:1.3.3")
    
    // 权限管理
    implementation("dev.icerock.moko:permissions-compose:0.18.0")
    
    // 导航和依赖注入 (可选)
    implementation("cafe.adriel.voyager:voyager-navigator:1.0.0")
    implementation("cafe.adriel.voyager:voyager-koin:1.0.0")
    implementation("io.insert-koin:koin-core:3.5.3")
}
```

### 2. 权限配置

在 `AndroidManifest.xml` 中添加必要权限：

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    
    <!-- 相机硬件特性 -->
    <uses-feature
        android:name="android.hardware.camera"
        android:required="false" />
    
    <!-- 权限声明 -->
    <uses-permission android:name="android.permission.CAMERA"/>
    <uses-permission android:name="android.permission.RECORD_AUDIO"/>
    <uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE"/>
    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE"/>
    <uses-permission android:name="android.permission.READ_MEDIA_IMAGES"/>
    <uses-permission android:name="android.permission.READ_MEDIA_VIDEO"/>
    
    <application
        android:theme="@android:style/Theme.Material.Light.NoActionBar">
        <!-- 你的 Activity 配置 -->
    </application>
</manifest>
```

### 3. 复制核心文件

将以下文件复制到你的项目中：

```
src/main/kotlin/your/package/camera/
├── CameraView.kt                    # 接口定义
├── CameraView.android.kt           # Android 实现
├── CameraScreen.kt                 # 完整相机界面
├── permissions/
│   ├── CameraPermissionScreen.kt   # 权限界面
│   ├── CameraPermissionViewModel.kt # 权限逻辑
│   └── CameraPermissionState.kt    # 权限状态
```

### 4. 包名调整

将所有文件中的包名从 `com.jetbrains.kmpapp` 修改为你的项目包名：

```kotlin
// 原始包名
package com.jetbrains.kmpapp

// 修改为你的包名
package your.package.name.camera
```

## 使用方法

### 基础使用

```kotlin
import androidx.compose.runtime.*
import your.package.name.camera.CameraPermissionScreen

@Composable
fun MyCameraActivity() {
    // 直接使用带权限管理的完整相机界面
    CameraPermissionScreen()
}
```

### 高级使用

```kotlin
import androidx.compose.runtime.*
import your.package.name.camera.EnhancedCameraView

@Composable
fun CustomCameraScreen() {
    var photoMessage by remember { mutableStateOf("") }
    var videoMessage by remember { mutableStateOf("") }
    
    EnhancedCameraView(
        onPhotoTaken = { success, message ->
            photoMessage = if (success) "照片保存成功" else "拍照失败: $message"
        },
        onVideoRecorded = { success, message, filePath ->
            videoMessage = if (success) "视频保存成功" else "录像失败: $message"
        },
        onRecordingStarted = {
            // 录像开始回调
        },
        onRecordingStopped = {
            // 录像停止回调
        }
    )
    
    // 显示状态消息
    if (photoMessage.isNotEmpty()) {
        Text(text = photoMessage)
    }
}
```



## API 参考

### CameraView 接口

```kotlin
@Composable
expect fun CameraView()

@Composable
expect fun EnhancedCameraView(
    onPhotoTaken: (Boolean, String) -> Unit = { _, _ -> },
    onVideoRecorded: (Boolean, String, String?) -> Unit = { _, _, _ -> },
    onRecordingStarted: () -> Unit = {},
    onRecordingStopped: () -> Unit = {}
)
```

### 回调参数说明

#### onPhotoTaken
- `success: Boolean` - 拍照是否成功
- `message: String` - 结果消息

#### onVideoRecorded
- `success: Boolean` - 录像是否成功
- `message: String` - 结果消息
- `filePath: String?` - 视频文件路径（可选）



## 功能特性详解

### 1. 相机控制
- **前后摄像头切换**: 点击切换按钮
- **闪光灯模式**: 关闭/开启/自动三种模式
- **变焦功能**: 双指手势缩放，支持1x-10x
- **拍照/录像**: 独立的拍照和录像按钮

### 2. 文件管理
- **自动命名**: 照片使用 `IMG_yyyyMMdd_HHmmss` 格式
- **自动命名**: 视频使用 `VID_yyyyMMdd_HHmmss` 格式
- **媒体库集成**: 自动保存到系统相册
- **Android 10+ 适配**: 支持分区存储

### 3. 权限处理
- **动态权限**: 运行时权限请求
- **权限状态管理**: 完整的权限状态跟踪
- **设置跳转**: 永久拒绝时引导用户到设置

### 4. 用户界面
- **录像时长显示**: 实时显示录像时长
- **状态反馈**: 操作成功/失败提示
- **变焦指示**: 变焦时显示当前倍数

## 自定义配置

### 修改相机质量

```kotlin
// 在 CameraView.android.kt 中修改
val recorder = Recorder.Builder()
    .setQualitySelector(QualitySelector.from(Quality.UHD)) // 4K
    .build()

val imageCapture = ImageCapture.Builder()
    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
    .setTargetAspectRatio(AspectRatio.RATIO_4_3) // 4:3 比例
    .build()
```

### 自定义UI样式

```kotlin
// 修改按钮样式
FloatingActionButton(
    onClick = { /* 拍照逻辑 */ },
    modifier = Modifier.size(72.dp),
    backgroundColor = Color.Blue // 自定义颜色
) {
    Icon(Icons.Default.Camera, contentDescription = "拍照")
}
```

### 添加自定义回调

```kotlin
@Composable
fun EnhancedCameraView(
    // 现有参数...
    onZoomChanged: (Float) -> Unit = {},
    onFlashModeChanged: (Int) -> Unit = {},
    onCameraSwitched: (Int) -> Unit = {}
) {
    // 在相应的事件处理中调用回调
}
```

## 故障排除

### 常见问题

1. **权限被拒绝**
   - 确保在 AndroidManifest.xml 中声明了所有必要权限
   - 检查目标 SDK 版本和权限适配

2. **相机初始化失败**
   - 确保设备有可用的相机
   - 检查是否有其他应用占用相机

3. **文件保存失败**
   - 检查存储权限
   - 确保有足够的存储空间

4. **录像无声音**
   - 确保声明了 RECORD_AUDIO 权限
   - 检查设备麦克风是否可用

### 调试技巧

```kotlin
// 启用详细日志
private const val TAG = "CameraSDK"

Log.d(TAG, "相机初始化开始")
Log.e(TAG, "错误信息: ${exception.message}", exception)
```

## 版本兼容性

- **最低 Android 版本**: API 24 (Android 7.0)
- **目标 Android 版本**: API 34 (Android 14)
- **Kotlin 版本**: 1.9.23+
- **Compose 版本**: 1.6.2+

## 许可证

本 SDK 基于原项目许可证，请确保遵守相关许可证条款。

## 技术支持

如果在集成过程中遇到问题，可以：

1. 检查本文档的故障排除部分
2. 查看原项目的示例代码
3. 提交 Issue 或联系开发团队

---

*最后更新: 2025年10月6日*