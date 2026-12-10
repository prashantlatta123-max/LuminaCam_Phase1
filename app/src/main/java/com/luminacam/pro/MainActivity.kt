package com.luminacam.pro

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.luminacam.pro.camera.Camera2Controller
import com.luminacam.pro.ui.screens.CameraScreen
import com.luminacam.pro.ui.theme.LuminaCamTheme
import com.luminacam.pro.ui.theme.MotoCharcoalBg
import com.luminacam.pro.ui.theme.MotoOlivePill
import com.luminacam.pro.ui.theme.MotoOlivePillText
import com.luminacam.pro.ui.theme.MotoSubtitleGray
import com.luminacam.pro.viewmodel.CameraViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: CameraViewModel by viewModels()
    private lateinit var cameraController: Camera2Controller
    private var hasCameraPermission by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (hasCameraPermission) {
            viewModel.updateDiagnostics(cameraController.inspectHardware())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        cameraController = Camera2Controller(this).apply {
            onCaptureReady = { tempFile, isFront ->
                viewModel.enqueueCapturedFile(tempFile, isFront)
            }
            onError = { msg ->
                viewModel.showToast(msg)
            }
        }

        hasCameraPermission = ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCameraPermission) {
            viewModel.updateDiagnostics(cameraController.inspectHardware())
        } else {
            requestNeededPermissions()
        }

        setContent {
            LuminaCamTheme {
                if (hasCameraPermission) {
                    CameraScreen(
                        viewModel = viewModel,
                        cameraController = cameraController
                    )
                } else {
                    PermissionPromptScreen(onGrant = { requestNeededPermissions() })
                }
            }
        }
    }

    private fun requestNeededPermissions() {
        val perms = mutableListOf(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    override fun onPause() {
        super.onPause()
        cameraController.stop()
    }
}

@Composable
private fun PermissionPromptScreen(onGrant: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MotoCharcoalBg)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Lumina Cam",
            color = MotoOlivePill,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Moto G31 Camera2 & Live Notification Processing ke liye Camera permission allow karein.",
            color = MotoSubtitleGray,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onGrant,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MotoOlivePill,
                contentColor = MotoOlivePillText
            )
        ) {
            Text("Allow Camera Permission", fontWeight = FontWeight.Bold)
        }
    }
}
