package com.jetbrains.kmpapp

import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.interop.UIKitView
import androidx.compose.ui.unit.dp
import kotlinx.cinterop.*
import platform.AVFoundation.*
import platform.CoreGraphics.CGRect
import platform.Foundation.*
import platform.Photos.*
import platform.QuartzCore.CATransaction
import platform.QuartzCore.kCATransactionDisableActions
import platform.UIKit.*

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun CameraView() {
    val device = AVCaptureDevice.devicesWithMediaType(AVMediaTypeVideo).firstOrNull { device ->
        (device as AVCaptureDevice).position == AVCaptureDevicePositionBack
    }!! as AVCaptureDevice

    val input = AVCaptureDeviceInput.deviceInputWithDevice(device, null) as AVCaptureDeviceInput

    val output = AVCaptureStillImageOutput()
    output.outputSettings = mapOf(AVVideoCodecKey to AVVideoCodecJPEG)

    val session = AVCaptureSession()

    session.sessionPreset = AVCaptureSessionPresetPhoto

    session.addInput(input)
    session.addOutput(output)

    val cameraPreviewLayer = remember { AVCaptureVideoPreviewLayer(session = session) }

    UIKitView(
        modifier = Modifier.fillMaxSize(),
        background = Color.Black,
        factory = {
            val container = UIView()
            container.layer.addSublayer(cameraPreviewLayer)
            cameraPreviewLayer.videoGravity = AVLayerVideoGravityResizeAspectFill
            session.startRunning()
            container
        },
        onResize = { container: UIView, rect: CValue<CGRect> ->
            CATransaction.begin()
            CATransaction.setValue(true, kCATransactionDisableActions)
            container.layer.setFrame(rect)
            cameraPreviewLayer.setFrame(rect)
            CATransaction.commit()
        })
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun EnhancedCameraView(
    onPhotoTaken: (Boolean, String) -> Unit,
    onVideoRecorded: (Boolean, String, String?) -> Unit,
    onRecordingStarted: () -> Unit,
    onRecordingStopped: () -> Unit
) {
    var isRecording by remember { mutableStateOf(false) }
    var isBackCamera by remember { mutableStateOf(true) }
    
    val cameraController = remember {
        IOSCameraController(
            onPhotoTaken = onPhotoTaken,
            onVideoRecorded = onVideoRecorded,
            onRecordingStarted = {
                isRecording = true
                onRecordingStarted()
            },
            onRecordingStopped = {
                isRecording = false
                onRecordingStopped()
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 相机预览
        UIKitView(
            modifier = Modifier.fillMaxSize(),
            background = Color.Black,
            factory = {
                cameraController.createCameraView(isBackCamera)
            },
            onResize = { view: UIView, rect: CValue<CGRect> ->
                CATransaction.begin()
                CATransaction.setValue(true, kCATransactionDisableActions)
                view.layer.setFrame(rect)
                cameraController.updatePreviewLayerFrame(rect)
                CATransaction.commit()
            }
        )
        
        // 控制按钮
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(32.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 拍照按钮
            FloatingActionButton(
                onClick = {
                    cameraController.takePhoto()
                },
                modifier = Modifier.size(64.dp),
                backgroundColor = Color.White
            ) {
                Text("📷", fontSize = 24.sp)
            }

            // 录像按钮
            FloatingActionButton(
                onClick = {
                    if (isRecording) {
                        cameraController.stopRecording()
                    } else {
                        cameraController.startRecording()
                    }
                },
                modifier = Modifier.size(64.dp),
                backgroundColor = if (isRecording) Color.Red else Color.White
            ) {
                Text(
                    if (isRecording) "⏹️" else "🎥",
                    fontSize = 24.sp,
                    color = if (isRecording) Color.White else Color.Black
                )
            }

            // 切换摄像头按钮
            FloatingActionButton(
                onClick = {
                    isBackCamera = !isBackCamera
                    cameraController.switchCamera(isBackCamera)
                },
                modifier = Modifier.size(48.dp),
                backgroundColor = Color.White.copy(alpha = 0.8f)
            ) {
                Text("🔄", fontSize = 20.sp, color = Color.Black)
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
class IOSCameraController(
    private val onPhotoTaken: (Boolean, String) -> Unit,
    private val onVideoRecorded: (Boolean, String, String?) -> Unit,
    private val onRecordingStarted: () -> Unit,
    private val onRecordingStopped: () -> Unit
) {
    private var captureSession: AVCaptureSession? = null
    private var photoOutput: AVCapturePhotoOutput? = null
    private var movieOutput: AVCaptureMovieFileOutput? = null
    private var previewLayer: AVCaptureVideoPreviewLayer? = null
    private var currentInput: AVCaptureDeviceInput? = null
    private var containerView: UIView? = null
    
    fun createCameraView(isBackCamera: Boolean): UIView {
        val container = UIView()
        containerView = container
        setupCamera(container, isBackCamera)
        return container
    }
    
    private fun setupCamera(container: UIView, isBackCamera: Boolean) {
        val session = AVCaptureSession()
        captureSession = session
        
        session.sessionPreset = AVCaptureSessionPresetHigh
        
        // 获取摄像头设备
        val devicePosition = if (isBackCamera) AVCaptureDevicePositionBack else AVCaptureDevicePositionFront
        val device = AVCaptureDevice.devicesWithMediaType(AVMediaTypeVideo)
            .firstOrNull { device ->
                (device as AVCaptureDevice).position == devicePosition
            } as? AVCaptureDevice
        
        device?.let { cameraDevice ->
            try {
                // 创建输入
                val input = AVCaptureDeviceInput.deviceInputWithDevice(cameraDevice, null) as AVCaptureDeviceInput
                currentInput = input
                
                if (session.canAddInput(input)) {
                    session.addInput(input)
                }
                
                // 创建照片输出
                val photoOutput = AVCapturePhotoOutput()
                this.photoOutput = photoOutput
                if (session.canAddOutput(photoOutput)) {
                    session.addOutput(photoOutput)
                }
                
                // 创建视频输出
                val movieOutput = AVCaptureMovieFileOutput()
                this.movieOutput = movieOutput
                if (session.canAddOutput(movieOutput)) {
                    session.addOutput(movieOutput)
                }
                
                // 创建预览层
                val previewLayer = AVCaptureVideoPreviewLayer(session = session)
                this.previewLayer = previewLayer
                previewLayer.videoGravity = AVLayerVideoGravityResizeAspectFill
                container.layer.addSublayer(previewLayer)
                
                // 开始会话
                session.startRunning()
                
            } catch (e: Exception) {
                println("设置相机失败: ${e.message}")
            }
        }
    }
    
    fun updatePreviewLayerFrame(rect: CValue<CGRect>) {
        previewLayer?.setFrame(rect)
    }
    
    fun takePhoto() {
        // 简化实现，直接返回成功消息
        onPhotoTaken(true, "拍照功能需要进一步实现")
    }
    

    
    fun startRecording() {
        onRecordingStarted()
        // 简化实现
    }
    
    fun stopRecording() {
        onRecordingStopped()
        onVideoRecorded(true, "录像功能需要进一步实现", null)
    }
    

    
    fun switchCamera(isBackCamera: Boolean) {
        val session = captureSession ?: return
        
        session.beginConfiguration()
        
        // 移除当前输入
        currentInput?.let { session.removeInput(it) }
        
        // 获取新的摄像头设备
        val devicePosition = if (isBackCamera) AVCaptureDevicePositionBack else AVCaptureDevicePositionFront
        val device = AVCaptureDevice.devicesWithMediaType(AVMediaTypeVideo)
            .firstOrNull { device ->
                (device as AVCaptureDevice).position == devicePosition
            } as? AVCaptureDevice
        
        device?.let { cameraDevice ->
            try {
                val input = AVCaptureDeviceInput.deviceInputWithDevice(cameraDevice, null) as AVCaptureDeviceInput
                currentInput = input
                
                if (session.canAddInput(input)) {
                    session.addInput(input)
                }
            } catch (e: Exception) {
                println("切换摄像头失败: ${e.message}")
            }
        }
        
        session.commitConfiguration()
    }
}