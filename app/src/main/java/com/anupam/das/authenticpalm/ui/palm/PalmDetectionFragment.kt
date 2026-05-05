package com.anupam.das.authenticpalm.ui.palm

import androidx.fragment.app.viewModels

import com.anupam.das.authenticpalm.R


import android.Manifest
import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.anupam.das.authenticpalm.data.model.CameraType
import com.anupam.das.authenticpalm.data.model.DetectionResult
import com.anupam.das.authenticpalm.data.model.HandType
import com.anupam.das.authenticpalm.data.model.LightCondition
import com.anupam.das.authenticpalm.data.model.PalmData
import com.anupam.das.authenticpalm.databinding.FragmentPalmDetectionBinding
import com.anupam.das.authenticpalm.ui.base.BaseActivity
import com.anupam.das.authenticpalm.utils.CameraAdjustmentHelper
import com.anupam.das.authenticpalm.utils.CameraHelper
import com.anupam.das.authenticpalm.utils.ImageProxyHelper
import com.anupam.das.authenticpalm.utils.PermissionHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PalmDetectionFragment : Fragment() {

    // -------------------------------------------------------
    // Binding + ViewModel
    // -------------------------------------------------------

    private var _binding: FragmentPalmDetectionBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PalmDetectionViewModel by viewModels()

    @Inject
    lateinit var cameraHelper: CameraHelper

    // -------------------------------------------------------
    // Lifecycle — onCreateView
    // -------------------------------------------------------

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPalmDetectionBinding.inflate(inflater, container, false)
        return binding.root
    }

    // -------------------------------------------------------
    // Lifecycle — onViewCreated
    // -------------------------------------------------------

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        checkPermissionsAndStartCamera()
        setupClickListeners()
        observeViewModel()
    }

    // -------------------------------------------------------
    // Permission Check → Start Camera
    // -------------------------------------------------------

    private fun checkPermissionsAndStartCamera() {
        val baseActivity = activity as? BaseActivity ?: return

        baseActivity.requestMultiplePermissions(
            PermissionHelper.ALL_PERMISSIONS
        ) { allGranted ->
            if (allGranted) {
                startCamera()
            } else {
                showError("Camera and storage permissions are required.")
                binding.btnCapture.isEnabled = false
            }
        }
    }

    // -------------------------------------------------------
    // Start CameraX
    // -------------------------------------------------------

    private fun startCamera() {
        cameraHelper.startCamera(
            context         = requireContext(),
            lifecycleOwner  = viewLifecycleOwner,
            previewView     = binding.previewView,
            cameraType      = CameraType.REAR,
            onAnalysisResult = { analysisData ->
                // Called every frame on background thread
                requireActivity().runOnUiThread {
                    viewModel.onCameraAnalysisResult(analysisData)

                    // Adjust camera exposure live
                    // camera reference via cameraHelper
                }
            },
            onCameraReady = { camera ->
                requireActivity().runOnUiThread {
                    setupTapToFocus(camera)
                }
            }
        )
    }

    // -------------------------------------------------------
    // Tap to Focus
    // -------------------------------------------------------

    private fun setupTapToFocus(
        camera: androidx.camera.core.Camera
    ) {
        binding.previewView.setOnTouchListener { _, event ->
            if (event.action == android.view.MotionEvent.ACTION_UP) {
                cameraHelper.focusAtPoint(
                    x                    = event.x,
                    y                    = event.y,
                    meteringPointFactory = binding.previewView.meteringPointFactory
                )
            }
            true
        }
    }

    // -------------------------------------------------------
    // Click Listeners
    // -------------------------------------------------------

    private fun setupClickListeners() {

        // Left hand button
        binding.btnLeftHand.setOnClickListener {
            viewModel.setHandType(HandType.LEFT)
            updateHandTypeUI(HandType.LEFT)
            showToast("Left hand selected ✋")
        }

        // Right hand button
        binding.btnRightHand.setOnClickListener {
            viewModel.setHandType(HandType.RIGHT)
            updateHandTypeUI(HandType.RIGHT)
            showToast("Right hand selected 🤚")
        }

        // Capture button
        binding.btnCapture.setOnClickListener {
            captureAndDetectPalm()
        }
    }

    // -------------------------------------------------------
    // Capture Palm Image
    // -------------------------------------------------------

    private fun captureAndDetectPalm() {
        val baseActivity = activity as? BaseActivity ?: return

        // Validate hand type selected first
        if (viewModel.handType.value == HandType.UNKNOWN) {
            showToast("Please select Left or Right hand first")
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // Start scan line animation
                binding.palmOverlayView.startScanning()
                binding.btnCapture.isEnabled = false

                // Capture image from CameraX
                val imageProxy = cameraHelper.captureImage()

                // Convert to Bitmap
                val bitmap: Bitmap = ImageProxyHelper.imageProxyToBitmap(imageProxy)
                imageProxy.close()

                // Pass to ViewModel for processing
                viewModel.capturePalm(bitmap)

            } catch (e: Exception) {
                binding.palmOverlayView.stopScanning()
                binding.btnCapture.isEnabled = true
                showError("Capture failed: ${e.message}")
            }
        }
    }

    // -------------------------------------------------------
    // Observe ViewModel States
    // -------------------------------------------------------

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

                // 1. Palm Detection State
                launch {
                    viewModel.palmDetectionState.collect { state ->
                        handleDetectionState(state)
                    }
                }

                // 2. Hand Type
                launch {
                    viewModel.handType.collect { handType ->
                        updateHandTypeUI(handType)
                    }
                }

                // 3. Light Condition
                launch {
                    viewModel.lightCondition.collect { condition ->
                        updateLightUI(condition)
                    }
                }

                // 4. Light Message
                launch {
                    viewModel.lightMessage.collect { message ->
                        if (message.isNotEmpty()) {
                            binding.tvGuideText.text = message
                        }
                    }
                }

                // 5. Dorsal Warning
                launch {
                    viewModel.dorsalWarning.collect { warning ->
                        if (warning != null) {
                            binding.tvDorsalWarning.visibility = View.VISIBLE
                            binding.tvDorsalWarning.text       = warning
                        } else {
                            binding.tvDorsalWarning.visibility = View.GONE
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------
    // Handle Detection State
    // -------------------------------------------------------

    private fun handleDetectionState(state: DetectionResult<PalmData>) {
        when (state) {

            is DetectionResult.Loading -> {
                showLoading(true)
                binding.palmOverlayView.startScanning()
                binding.tvGuideText.text = "Detecting palm..."
            }

            is DetectionResult.Success -> {
                showLoading(false)
                binding.palmOverlayView.stopScanning()
                binding.btnCapture.isEnabled = true

                val palmData = state.data

                // Show minutiae points on overlay
                binding.palmOverlayView.setMinutiaePoints(palmData.minutiaePoints)
                binding.palmOverlayView.setMatched(true)

                showToast("Palm detected! ${palmData.handType.name} hand ✅")
                binding.tvGuideText.text =
                    "${palmData.minutiaePoints.size} minutiae points extracted"

                // Navigate to Finger Detection after short delay
                binding.root.postDelayed({
                    navigateToFingerDetection()
                }, 1500)
            }

            is DetectionResult.Error -> {
                showLoading(false)
                binding.palmOverlayView.stopScanning()
                binding.btnCapture.isEnabled = true
                binding.palmOverlayView.setMatched(false)
                showError(state.message)
                binding.tvGuideText.text = "Place your palm inside the outline"
            }

            is DetectionResult.Idle -> {
                showLoading(false)
                binding.btnCapture.isEnabled = true
                binding.tvGuideText.text = "Place your palm inside the outline"
            }
        }
    }

    // -------------------------------------------------------
    // Update Hand Type UI
    // -------------------------------------------------------

    private fun updateHandTypeUI(handType: HandType) {
        val leftColor  = if (handType == HandType.LEFT)
            requireContext().getColor(android.R.color.white)
        else requireContext().getColor(android.R.color.darker_gray)

        val rightColor = if (handType == HandType.RIGHT)
            requireContext().getColor(android.R.color.white)
        else requireContext().getColor(android.R.color.darker_gray)

        binding.btnLeftHand.setTextColor(leftColor)
        binding.btnRightHand.setTextColor(rightColor)

        binding.tvHandType.text = when (handType) {
            HandType.LEFT    -> "✋ Left Hand"
            HandType.RIGHT   -> "🤚 Right Hand"
            HandType.UNKNOWN -> "Detecting hand..."
        }
    }

    // -------------------------------------------------------
    // Update Light Condition UI
    // -------------------------------------------------------

    private fun updateLightUI(condition: LightCondition) {
        val color = CameraAdjustmentHelper.getLightIndicatorColor(condition)
        binding.lightIndicatorDot.backgroundTintList =
            android.content.res.ColorStateList.valueOf(color)

        binding.tvLightStatus.text = when (condition) {
            LightCondition.LOW_LIGHT    -> "Low Light ⚠️"
            LightCondition.BRIGHT_LIGHT -> "Bright Light ⚠️"
            LightCondition.NORMAL_LIGHT -> "Good Light ✅"
        }
    }

    // -------------------------------------------------------
    // Navigate to Finger Detection
    // -------------------------------------------------------

    private fun navigateToFingerDetection() {
        findNavController().navigate(
            R.id.action_palm_to_finger
        )
    }

    // -------------------------------------------------------
    // Loading Overlay
    // -------------------------------------------------------

    private fun showLoading(show: Boolean) {
        binding.loadingOverlay.visibility =
            if (show) View.VISIBLE else View.GONE
    }

    // -------------------------------------------------------
    // Error + Toast helpers
    // -------------------------------------------------------

    private fun showError(message: String) {
        binding.tvDorsalWarning.visibility = View.VISIBLE
        binding.tvDorsalWarning.text       = message
        binding.tvDorsalWarning.setTextColor(
            requireContext().getColor(android.R.color.holo_red_light)
        )

        // Auto-hide after 3 seconds
        binding.tvDorsalWarning.postDelayed({
            binding.tvDorsalWarning.visibility = View.GONE
        }, 3000)
    }

    private fun showToast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    // -------------------------------------------------------
    // Lifecycle Cleanup
    // -------------------------------------------------------

    override fun onPause() {
        super.onPause()
        binding.palmOverlayView.stopScanning()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        cameraHelper.releaseCamera()
        _binding = null
    }
}