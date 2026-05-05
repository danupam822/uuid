package com.anupam.das.authenticpalm.ui.result

import androidx.fragment.app.viewModels

import com.anupam.das.authenticpalm.R


import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.anupam.das.authenticpalm.data.model.CameraType
import com.anupam.das.authenticpalm.data.model.FingerData
import com.anupam.das.authenticpalm.data.model.FingerType
import com.anupam.das.authenticpalm.data.model.HandType
import com.anupam.das.authenticpalm.databinding.FragmentResultBinding
import com.anupam.das.authenticpalm.ui.finger.ResultSummary
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch


@AndroidEntryPoint
class ResultFragment : Fragment() {

    // -------------------------------------------------------
    // Binding + ViewModel
    // -------------------------------------------------------

    private var _binding: FragmentResultBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ResultViewModel by viewModels()

    // -------------------------------------------------------
    // onCreateView
    // -------------------------------------------------------

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentResultBinding.inflate(inflater, container, false)
        return binding.root
    }

    // -------------------------------------------------------
    // onViewCreated
    // -------------------------------------------------------

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        observeViewModel()
        setupClickListeners()
    }

    // -------------------------------------------------------
    // Observe ViewModel
    // -------------------------------------------------------

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

                // Result Summary
                launch {
                    viewModel.resultSummary.collect { summary ->
                        if (summary != null) {
                            bindResultSummary(summary)
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------
    // Bind Result Summary to UI
    // -------------------------------------------------------

    private fun bindResultSummary(summary: ResultSummary) {

        // ── Header ───────────────────────────────────────────
        binding.tvResultIcon.text = if (summary.totalFingers == 5) "✅" else "⚠️"

        binding.tvResultTitle.text = if (summary.totalFingers == 5)
            "Scan Complete" else "Partial Scan"

        val handLabel = when (summary.handType) {
            HandType.LEFT    -> "Left Hand"
            HandType.RIGHT   -> "Right Hand"
            HandType.UNKNOWN -> "Unknown Hand"
            else -> {}
        }
        binding.tvResultSubtitle.text =
            "$handLabel · ${summary.totalFingers} Finger(s) Captured"

        // ── Camera Scores ────────────────────────────────────

        // Blur
        val blurLabel = viewModel.getBlurLabel(summary.blurScore)
        binding.tvBlurScore.text  = viewModel.formatScore(summary.blurScore)
        binding.tvBlurLabel.text  = " · $blurLabel"
        binding.tvBlurScore.setTextColor(
            if (summary.blurScore >= 100f)
                Color.parseColor("#4CAF50")
            else
                Color.parseColor("#F44336")
        )

        // Brightness
        val brightnessLabel = viewModel.getBrightnessLabel(summary.brightnessScore)
        binding.tvBrightnessScore.text = viewModel.formatScore(summary.brightnessScore)
        binding.tvBrightnessLabel.text = " · $brightnessLabel"
        binding.tvBrightnessScore.setTextColor(
            when {
                summary.brightnessScore < 60f  -> Color.parseColor("#F44336")
                summary.brightnessScore > 200f -> Color.parseColor("#FFC107")
                else                           -> Color.parseColor("#4CAF50")
            }
        )

        // Focus Distance
        binding.tvFocusDistance.text =
            viewModel.formatScore(summary.focusDistance, " m")

        // Focal Length
        binding.tvFocalLength.text =
            viewModel.formatScore(summary.focalLength, " mm")

        // Aperture
        binding.tvApertureScore.text =
            if (summary.apertureScore == 0f) "N/A"
            else "f/${viewModel.formatScore(summary.apertureScore)}"

        // Camera Type
        binding.tvCameraType.text = when (summary.cameraType) {
            CameraType.FRONT -> "Front Camera"
            CameraType.REAR  -> "Rear Camera"
            else -> {}
        } as CharSequence?

        // ── Finger List ──────────────────────────────────────
        bindFingerList(summary.capturedFingers)
    }

    // -------------------------------------------------------
    // Bind Finger Result Rows
    // -------------------------------------------------------

    private fun bindFingerList(fingers: List<FingerData>) {
        binding.fingerListContainer.removeAllViews()

        // Show all 5 finger types — green if captured, grey if not
        FingerType.values().forEach { fingerType ->
            val captured = fingers.firstOrNull { it.fingerType == fingerType }
            val row      = buildFingerRow(fingerType, captured)
            binding.fingerListContainer.addView(row)
        }
    }

    // -------------------------------------------------------
    // Build Single Finger Row View
    // -------------------------------------------------------

    private fun buildFingerRow(
        fingerType: FingerType,
        fingerData: FingerData?
    ): View {
        val context = requireContext()

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 }
            gravity = android.view.Gravity.CENTER_VERTICAL
        }

        // Finger name
        val nameText = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            text      = fingerType.label
            textSize  = 13f
            setTextColor(Color.parseColor("#AAAAAA"))
        }

        // Status
        val statusText = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )

            if (fingerData != null) {
                text = "✅ Matched"
                setTextColor(Color.parseColor("#4CAF50"))
            } else {
                text = "— Skipped"
                setTextColor(Color.parseColor("#666666"))
            }

            textSize     = 13f
            typeface     = android.graphics.Typeface.DEFAULT_BOLD
        }

        // Blur score per finger
        val blurText = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = 12 }

            text = if (fingerData != null)
                "Blur: %.0f".format(fingerData.blurScore)
            else ""

            textSize = 11f
            setTextColor(Color.parseColor("#555555"))
        }

        row.addView(nameText)
        row.addView(statusText)
        row.addView(blurText)

        return row
    }

    // -------------------------------------------------------
    // Click Listeners
    // -------------------------------------------------------

    private fun setupClickListeners() {

        // Scan Again — reset and go back to Palm Detection
        binding.btnScanAgain.setOnClickListener {
            viewModel.resetSession()
            findNavController().navigate(
                R.id.palmDetectionFragment
            )
        }

        // View Saved Files — open gallery / file browser
        binding.btnViewFiles.setOnClickListener {
            openFingerDataFolder()
        }
    }

    // -------------------------------------------------------
    // Open "Finger Data" folder
    // -------------------------------------------------------

    private fun openFingerDataFolder() {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    android.net.Uri.parse(
                        Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_PICTURES
                        ).absolutePath + "/Finger Data"
                    ),
                    "resource/folder"
                )
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
        } catch (e: Exception) {
            // Fallback — open gallery
            val fallback = Intent(Intent.ACTION_VIEW).apply {
                type  = "image/*"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(fallback)
        }
    }

    // -------------------------------------------------------
    // Lifecycle
    // -------------------------------------------------------

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}