package com.jetbrains.kmpapp

import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
expect fun CameraView()

@Composable
expect fun EnhancedCameraView(
    onPhotoTaken: (Boolean, String) -> Unit = { _, _ -> },
    onVideoRecorded: (Boolean, String, String?) -> Unit = { _, _, _ -> },
    onRecordingStarted: () -> Unit = {},
    onRecordingStopped: () -> Unit = {}
)

@Composable
fun CameraScreen() {
    var isRecording by remember { mutableStateOf(false) }
    var recordingMessage by remember { mutableStateOf("") }
    var photoMessage by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize()) {
        // 相机预览
        EnhancedCameraView(
            onPhotoTaken = { success, message ->
                photoMessage = message
            },
            onVideoRecorded = { success, message, filePath ->
                recordingMessage = message
            },
            onRecordingStarted = {
                isRecording = true
                recordingMessage = "正在录像..."
            },
            onRecordingStopped = {
                isRecording = false
            }
        )

        // 状态消息显示
        if (photoMessage.isNotEmpty() && !isRecording) {
            Card(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                backgroundColor = if (photoMessage.contains("失败")) Color.Red.copy(alpha = 0.8f) else Color.Green.copy(alpha = 0.8f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (photoMessage.contains("失败")) "❌" else "✅",
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = photoMessage,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
            }
            LaunchedEffect(photoMessage) {
                kotlinx.coroutines.delay(2500)
                photoMessage = ""
            }
        }

        if (recordingMessage.isNotEmpty() && !isRecording) {
            Card(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                backgroundColor = if (recordingMessage.contains("失败")) Color.Red.copy(alpha = 0.8f) else Color.Green.copy(alpha = 0.8f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (recordingMessage.contains("失败")) "❌" else "✅",
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = recordingMessage,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
            }
            LaunchedEffect(recordingMessage) {
                kotlinx.coroutines.delay(2500)
                recordingMessage = ""
            }
        }
    }
}