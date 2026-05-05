package com.anupam.das.authenticpalm.ui.base


import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import com.anupam.das.authenticpalm.R
import com.anupam.das.authenticpalm.utils.PermissionHelper



abstract class BaseActivity : AppCompatActivity() {

    private var permissionCallback: ((Boolean) -> Unit)? = null

    // -------------------------------------------------------
    // Permission Launchers
    // -------------------------------------------------------

    private val singlePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            permissionCallback?.invoke(isGranted)
            permissionCallback = null
        }

    private val multiplePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val allGranted = results.values.all { it }
            permissionCallback?.invoke(allGranted)
            permissionCallback = null
        }

    // -------------------------------------------------------
    // Lifecycle
    // -------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // ❌ Removed setupNavController() — was causing ActionBar crash
    }

    // -------------------------------------------------------
    // Fragment Management
    // -------------------------------------------------------

    fun replaceFragment(
        fragment: Fragment,
        containerId: Int = R.id.nav_host_fragment,
        addToBackStack: Boolean = true,
        tag: String? = null
    ) {
        supportFragmentManager.beginTransaction()
            .replace(containerId, fragment, tag)
            .apply { if (addToBackStack) addToBackStack(tag) }
            .commit()
    }

    fun popBackStack() {
        supportFragmentManager.popBackStack()
    }

    // -------------------------------------------------------
    // Permission Helpers
    // -------------------------------------------------------

    fun requestSinglePermission(
        permission: String,
        callback: (Boolean) -> Unit
    ) {
        permissionCallback = callback
        when {
            isPermissionGranted(permission) -> callback(true)
            shouldShowRequestPermissionRationale(permission) -> {
                showPermissionRationale(permission) {
                    singlePermissionLauncher.launch(permission)
                }
            }
            else -> singlePermissionLauncher.launch(permission)
        }
    }

    fun requestMultiplePermissions(
        permissions: Array<String>,
        callback: (Boolean) -> Unit
    ) {
        permissionCallback = callback
        val notGranted = permissions.filter { !isPermissionGranted(it) }
        when {
            notGranted.isEmpty() -> callback(true)
            else -> multiplePermissionLauncher.launch(notGranted.toTypedArray())
        }
    }

    fun isPermissionGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) ==
                PackageManager.PERMISSION_GRANTED
    }

    fun areAllPermissionsGranted(permissions: Array<String>): Boolean {
        return permissions.all { isPermissionGranted(it) }
    }

    private fun showPermissionRationale(
        permission: String,
        onProceed: () -> Unit
    ) {
        val message = PermissionHelper.getRationaleMessage(permission)
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Permission Required")
            .setMessage(message)
            .setPositiveButton("Grant") { _, _ -> onProceed() }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
                permissionCallback?.invoke(false)
                permissionCallback = null
            }
            .show()
    }

    // -------------------------------------------------------
    // Toast Helpers
    // -------------------------------------------------------

    fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    fun showLongToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}