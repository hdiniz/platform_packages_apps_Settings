package com.android.settings.applications

import android.Manifest
import android.app.settings.SettingsEnums
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.GosPackageState
import android.content.pm.PackageManager
import android.ext.settings.ExtSettings
import android.ext.settings.app.AppSwitch
import android.ext.settings.app.AswBlockFrontCamera
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.ext.AbstractListPreferenceController
import com.android.settings.ext.ExtSettingControllerHelper
import com.android.settings.ext.RadioButtonPickerFragment2
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settings.spa.app.appinfo.AswPreference
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.spaprivileged.model.app.PackageManagers.hasRequestPermission
import com.android.settingslib.widget.FooterPreference
import com.android.settingslib.widget.TopIntroPreference

object AswAdapterBlockFrontCamera : AswAdapter<AswBlockFrontCamera>() {

    override fun getAppSwitch() = AswBlockFrontCamera.I

    override fun getAswTitle(ctx: Context) = ctx.getText(R.string.app_block_front_camera_title)
    override fun getOnTitle(ctx: Context) = ctx.getText(R.string.app_block_front_camera_blocked)
    override fun getOffTitle(ctx: Context) = ctx.getText(R.string.app_block_front_camera_allowed)

    override fun getNotificationToggleTitle(ctx: Context) =
        ctx.getText(R.string.app_block_front_camera_notification)
    override fun getNotificationToggleSummary(ctx: Context) =
        ctx.getText(R.string.app_block_front_camera_notification_summary)
    override fun isNotificationToggleEnabled(appSwitchState: Boolean) = appSwitchState

    override fun getDetailFragmentClass() = AppBlockFrontCameraFragment::class

    override fun shouldIncludeInAppListPage(app: ApplicationInfo, gosPs: GosPackageState) =
        app.hasRequestPermission(Manifest.permission.CAMERA)
}

@Composable
fun AppBlockFrontCameraPreference(app: ApplicationInfo) {
    val requestsCamera = remember(app) { app.hasRequestPermission(Manifest.permission.CAMERA) }
    if (requestsCamera) {
        AswPreference(LocalContext.current, app, AswAdapterBlockFrontCamera)
    }
}

class AppBlockFrontCameraFragment : AswAppInfoFragment<AswBlockFrontCamera>() {

    override fun getAswAdapter() = AswAdapterBlockFrontCamera

    // the setting is checked on each camera open, there's no need to restart the app
    override fun shouldKillUidAfterChange() = false

    override fun getSummaryForDefaultValueReason(dvr: Int): CharSequence? {
        val id = when (dvr) {
            AppSwitch.DVR_DEFAULT_SETTING -> R.string.app_block_front_camera_dvr_default_setting
            else -> return null
        }
        return getText(id)
    }

    override fun getOnSummary() = getText(R.string.app_block_front_camera_blocked_summary)

    override fun getOffSummary() = getText(R.string.app_block_front_camera_allowed_summary)

    override fun getSummaryForImmutabilityReason(ir: Int): CharSequence? {
        val id = when (ir) {
            AppSwitch.IR_IS_SYSTEM_APP -> R.string.app_block_front_camera_ir_is_system_app
            else -> return null
        }
        return getText(id)
    }

    override fun updateFooter(fp: FooterPreference) {
        val footer = getText(R.string.app_block_front_camera_footer)
        val packageManager = requireContext().packageManager
        val uidPackages = packageManager.getPackagesForUid(getAppInfo().uid) ?: emptyArray()
        if (uidPackages.size < 2) {
            fp.title = footer
            return
        }

        val packageList = uidPackages.joinToString("\n") { packageName ->
            val label = try {
                packageManager.getApplicationInfoAsUser(packageName, 0, mUserId)
                    .loadLabel(packageManager)
            } catch (_: PackageManager.NameNotFoundException) {
                packageName
            }
            "• $label"
        }
        fp.title = footer.toString() + "\n\n" +
            getString(R.string.app_block_front_camera_shared_uid_warning, packageList)
    }
}

@SearchIndexable
class FrontCameraAccessFragment : DashboardFragment() {
    override fun getPreferenceScreenResId() = R.xml.app_front_camera_access

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "FrontCameraAccess"

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.app_front_camera_access)
    }
}

class BlockFrontCameraAppListPrefController(context: Context, preferenceKey: String) :
    AswAppListPrefController(context, preferenceKey, AswAdapterBlockFrontCamera) {

    override fun getAvailabilityStatus() = AVAILABLE
}

class AppDefaultBlockFrontCameraPrefController(context: Context, preferenceKey: String) :
    AbstractListPreferenceController(context, preferenceKey) {

    override fun getAvailabilityStatus() =
        ExtSettingControllerHelper.getGlobalSettingAvailability(mContext)

    override fun getEntries(entries: Entries) {
        entries.add(
            R.string.app_block_front_camera_allowed,
            R.string.app_default_block_front_camera_allowed_summary,
            ACCESS_ALLOW,
        )
        entries.add(
            R.string.app_block_front_camera_blocked,
            R.string.app_default_block_front_camera_blocked_summary,
            ACCESS_BLOCK,
        )
    }

    override fun addPrefsBeforeList(
        fragment: RadioButtonPickerFragment2,
        screen: PreferenceScreen,
    ) {
        val description = TopIntroPreference(screen.context)
        description.setTitle(R.string.app_default_block_front_camera_description)
        screen.addPreference(description)
    }

    override fun getCurrentValue(): Int {
        if (ExtSettings.BLOCK_FRONT_CAMERA_BY_DEFAULT.get(mContext)) {
            return ACCESS_BLOCK
        }
        return ACCESS_ALLOW
    }

    override fun setValue(value: Int): Boolean {
        val block = when (value) {
            ACCESS_ALLOW -> false
            ACCESS_BLOCK -> true
            else -> return false
        }
        return ExtSettings.BLOCK_FRONT_CAMERA_BY_DEFAULT.put(mContext, block)
    }

    private companion object {
        const val ACCESS_ALLOW = 0
        const val ACCESS_BLOCK = 1
    }
}
