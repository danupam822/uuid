package com.anupam.das.authenticpalm.ui.finger


import android.graphics.Bitmap
import android.graphics.Color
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
import com.anupam.das.authenticpalm.R
import com.anupam.das.authenticpalm.data.model.CameraType
import com.anupam.das.authenticpalm.data.model.DetectionResult
import com.anupam.das.authenticpalm.data.model.FingerData
import com.anupam.das.authenticpalm.data.model.FingerType
import com.anupam.das.authenticpalm.data.model.HandType
import com.anupam.das.authenticpalm.data.model.LightCondition
import com.anupam.das.authenticpalm.databinding.FragmentFingerDetectionBinding
import com.anupam.das.authenticpalm.ui.base.BaseActivity
import com.anupam.das.authenticpalm.utils.CameraAdjustmentHelper
import com.anupam.das.authenticpalm.utils.CameraHelper
import com.anupam.das.authenticpalm.utils.ImageProxyHelper
import com.anupam.das.authenticpalm.utils.PermissionHelper

import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class FingerDetectionFragment : Fragment() {

    // -------------------------------------------------------
    // Binding + ViewModel
    // -------------------------------------------------------

    private var _binding: FragmentFingerDetectionBinding? = null
    private val binding get() = _binding!!

    private val viewModel: FingerDetectionViewModel by viewModels()

    @Inject
    lateinit var cameraHelper: CameraHelper

    // -------------------------------------------------------
    // onCreateView
    // -------------------------------------------------------

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFingerDetectionBinding.inflate(inflater, container, false)
        return binding.root
    }

    // -------------------------------------------------------
    // onViewCreated
    // -------------------------------------------------------

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        checkPermissionsAndStartCamera()
        setupClickListeners()
        observeViewModel()
        initSessionUI()
    }

    // -------------------------------------------------------
    // Init UI with palm session data
    // -------------------------------------------------------

    private fun initSessionUI() {
        val palmData = viewModel.currentPalmData.value
        val handType = palmData?.handType ?: HandType.UNKNOWN

        binding.tvHandBadge.text = when (handType) {
            HandType.LEFT    -> "✋ Left Hand"
            HandType.RIGHT   -> "🤚 Right Hand"
            HandType.UNKNOWN -> "Unknown Hand"
        }

        updateFingerProgressDots(FingerType.THUMB)
        binding.tvFingerProgress.text = "0/5"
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
                showError("Camera permission is required to scan fingers.")
                binding.btnCapture.isEnabled = false
            }
        }
    }

    // -------------------------------------------------------
    // Start CameraX
    // -------------------------------------------------------

    private fun startCamera() {
        cameraHelper.startCamera(
            context          = requireContext(),
            lifecycleOwner   = viewLifecycleOwner,
            previewView      = binding.previewView,
            cameraType       = CameraType.REAR,
            onAnalysisResult = { analysisData ->
                requireActivity().runOnUiThread {
                    viewModel.onCameraAnalysisResult(analysisData)
                }
            },
            onCameraReady    = { camera ->
                requireActivity().runOnUiThread {
                    setupTapToFocus()
                }
            }
        )
    }

    // -------------------------------------------------------
    // Tap to Focus
    // -------------------------------------------------------

    private fun setupTapToFocus() {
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

        // Capture button
        binding.btnCapture.setOnClickListener {
            captureAndValidateFinger()
        }

        // Retake button
        binding.btnRetake.setOnClickListener {
            viewModel.retakeCurrentFinger()
            binding.fingerOverlayView.resetState()
            binding.btnRetake.visibility = View.GONE
            binding.tvErrorMessage.visibility = View.GONE
            binding.tvGuideText.text = getGuideText()
        }

        // Skip button
        binding.btnSkip.setOnClickListener {
            viewModel.skipCurrentFinger()
            binding.fingerOverlayView.resetState()
            binding.tvErrorMessage.visibility = View.GONE
        }
    }

    // -------------------------------------------------------
    // Capture + Validate Finger
    // -------------------------------------------------------

    private fun captureAndValidateFinger() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // Disable capture during processing
                binding.btnCapture.isEnabled = false
                binding.fingerOverlayView.startScanning()

                // Capture image
                val imageProxy = cameraHelper.captureImage()
                val bitmap: Bitmap = ImageProxyHelper.imageProxyToBitmap(imageProxy)
                imageProxy.close()

                // Send to ViewModel
                viewModel.captureAndValidateFinger(bitmap)

            } catch (e: Exception) {
                binding.btnCapture.isEnabled = true
                binding.fingerOverlayView.resetState()
                showError("Capture failed: ${e.message}")
            }
        }
    }

    // -------------------------------------------------------
    // Observe ViewModel
    // -------------------------------------------------------

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

                // 1. Detection State
                launch {
                    viewModel.fingerDetectionState.collect { state ->
                        handleDetectionState(state)
                    }
                }

                // 2. Current Finger Type
                launch {
                    viewModel.currentFingerType.collect { fingerType ->
                        updateCurrentFingerUI(fingerType)
                    }
                }

                // 3. Finger Progress
                launch {
                    viewModel.fingerProgress.collect { progress ->
                        binding.tvFingerProgress.text = progress
                    }
                }

                // 4. Light Condition
                launch {
                    viewModel.lightCondition.collect { condition ->
                        updateLightUI(condition)
                    }
                }

                // 5. Error Message
                launch {
                    viewModel.errorMessage.collect { error ->
                        if (error != null) {
                            showError(error)
                        } else {
                            binding.tvErrorMessage.visibility = View.GONE
                        }
                    }
                }

                // 6. Dorsal Warning
                launch {
                    viewModel.dorsalWarning.collect { warning ->
                        if (warning != null) {
                            showDorsalWarning(warning)
                        } else {
                            binding.tvErrorMessage.visibility = View.GONE
                        }
                    }
                }

                // 7. Toast Messages
                launch {
                    viewModel.toastMessage.collect { message ->
                        if (message != null) {
                            Toast.makeText(
                                requireContext(),
                                message,
                                Toast.LENGTH_SHORT
                            ).show()
                            viewModel.clearToast()
                        }
                    }
                }

                // 8. All Fingers Scanned
                launch {
                    viewModel.isAllFingersScanned.collect { allDone ->
                        if (allDone) {
                            navigateToResult()
                        }
                    }
                }

                // 9. Captured Fingers — update dots
                launch {
                    viewModel.capturedFingers.collect { fingers ->
                        updateAllFingerDots(fingers)
                    }
                }
            }
        }
    }

    // -------------------------------------------------------
    // Handle Detection State
    // -------------------------------------------------------

    private fun handleDetectionState(state: DetectionResult<FingerData>) {
        when (state) {

            is DetectionResult.Loading -> {
                showLoading(true)
                binding.tvGuideText.text   = "Validating finger..."
                binding.btnCapture.isEnabled = false
                binding.btnRetake.visibility = View.GONE
            }

            is DetectionResult.Success -> {
                showLoading(false)
                binding.btnCapture.isEnabled = true

                // Show success state on overlay
                binding.fingerOverlayView.showMatchSuccess(
                    emptyList() // minutiae shown via ViewModel if needed
                )

                binding.tvGuideText.text     = "✅ Finger matched!"
                binding.tvErrorMessage.visibility = View.GONE
                binding.btnRetake.visibility = View.GONE
            }

            is DetectionResult.Error -> {
                showLoading(false)
                binding.btnCapture.isEnabled = true

                // Show error state on overlay
                binding.fingerOverlayView.showMatchError()

                binding.tvGuideText.text     = "Try again"
                binding.btnRetake.visibility = View.VISIBLE
            }

            is DetectionResult.Idle -> {
                showLoading(false)
                binding.btnCapture.isEnabled = true
                binding.fingerOverlayView.resetState()
                binding.tvGuideText.text     = getGuideText()
                binding.btnRetake.visibility = View.GONE
            }
        }
    }

    // -------------------------------------------------------
    // Update Current Finger UI
    // -------------------------------------------------------

    private fun updateCurrentFingerUI(fingerType: FingerType) {
        binding.tvCurrentFinger.text = "Scan ${fingerType.label} Finger"
        binding.tvGuideText.text     = getGuideText()
        updateFingerProgressDots(fingerType)
    }

    // -------------------------------------------------------
    // Update Finger Progress Dots
    // -------------------------------------------------------

    private fun updateFingerProgressDots(currentFinger: FingerType) {
        val dots = listOf(
            binding.dotThumb,
            binding.dotIndex,
            binding.dotMiddle,
            binding.dotRing,
            binding.dotLittle
        )

        FingerType.values().forEachIndexed { index, fingerType ->
            val dot = dots[index]
            val tintColor = when {
                viewModel.isFingerCaptured(fingerType) ->
                    // Captured — green
                    "#4CAF50"
                fingerType == currentFinger ->
                    // Current — white pulsing
                    "#FFFFFF"
                else ->
                    // Not yet — dim white
                    "#55FFFFFF"
            }
            dot.backgroundTintList =
                android.content.res.ColorStateList.valueOf(
                    Color.parseColor(tintColor)
                )

            // Scale up current dot
            dot.scaleX = if (fingerType == currentFinger) 1.4f else 1.0f
            dot.scaleY = if (fingerType == currentFinger) 1.4f else 1.0f
        }
    }

    // -------------------------------------------------------
    // Update All Finger Dots after capture
    // -------------------------------------------------------

    private fun updateAllFingerDots(capturedFingers: List<FingerData>) {
        val currentFinger = viewModel.currentFingerType.value
        updateFingerProgressDots(currentFinger)
    }

    // -------------------------------------------------------
    // Update Light UI
    // -------------------------------------------------------

    private fun updateLightUI(condition: LightCondition) {
        val color = CameraAdjustmentHelper.getLightIndicatorColor(condition)
        binding.lightDot.backgroundTintList =
            android.content.res.ColorStateList.valueOf(color)

        binding.tvLightStatus.text = when (condition) {
            LightCondition.LOW_LIGHT    -> "Low Light ⚠️"
            LightCondition.BRIGHT_LIGHT -> "Bright ⚠️"
            LightCondition.NORMAL_LIGHT -> "Good Light ✅"
        }
    }

    // -------------------------------------------------------
    // Show Dorsal Warning — red text bottom
    // -------------------------------------------------------

    private fun showDorsalWarning(message: String) {
        binding.tvErrorMessage.visibility = View.VISIBLE
        binding.tvErrorMessage.text       = message
        binding.tvErrorMessage.setTextColor(Color.parseColor("#FF4444"))
    }

    // -------------------------------------------------------
    // Show Generic Error
    // -------------------------------------------------------

    private fun showError(message: String) {
        binding.tvErrorMessage.visibility = View.VISIBLE
        binding.tvErrorMessage.text       = message
        binding.tvErrorMessage.setTextColor(Color.parseColor("#FF4444"))

        // Auto-hide after 4 seconds
        binding.tvErrorMessage.postDelayed({
            if (_binding != null) {
                binding.tvErrorMessage.visibility = View.GONE
                viewModel.clearError()
            }
        }, 4000)
    }

    // -------------------------------------------------------
    // Guide Text per finger
    // -------------------------------------------------------

    private fun getGuideText(): String {
        return when (viewModel.currentFingerType.value) {
            FingerType.THUMB  -> "Place your Thumb inside the oval"
            FingerType.INDEX  -> "Place your Index finger inside the oval"
            FingerType.MIDDLE -> "Place your Middle finger inside the oval"
            FingerType.RING   -> "Place your Ring finger inside the oval"
            FingerType.LITTLE -> "Place your Little finger inside the oval"
        }
    }

    // -------------------------------------------------------
    // Loading Overlay
    // -------------------------------------------------------

    private fun showLoading(show: Boolean) {
        binding.loadingOverlay.visibility =
            if (show) View.VISIBLE else View.GONE
    }

    // -------------------------------------------------------
    // Navigate to Result Screen
    // -------------------------------------------------------

    private fun navigateToResult() {
        // Small delay to show final success state
        binding.root.postDelayed({
            if (_binding != null) {
                findNavController().navigate(
                    R.id.action_finger_to_result
                )
            }
        }, 1000)
    }

    // -------------------------------------------------------
    // Lifecycle
    // -------------------------------------------------------

    override fun onPause() {
        super.onPause()
        binding.fingerOverlayView.resetState()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        cameraHelper.releaseCamera()
        _binding = null
    }
}