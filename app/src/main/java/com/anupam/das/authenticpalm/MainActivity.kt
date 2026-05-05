package com.anupam.das.authenticpalm

import android.os.Bundle
import com.anupam.das.authenticpalm.databinding.ActivityMainBinding
import com.anupam.das.authenticpalm.ui.base.BaseActivity
import com.anupam.das.authenticpalm.utils.PermissionHelper
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // ❌ REMOVED setupActionBarWithNavController — causes crash with NoActionBar theme
        requestAppPermissions()
    }

    private fun requestAppPermissions() {
        requestMultiplePermissions(PermissionHelper.ALL_PERMISSIONS) { allGranted ->
            if (allGranted) {
                showToast("All permissions granted")
            } else {
                showLongToast("Some permissions denied. App may not work correctly.")
            }
        }
    }
}