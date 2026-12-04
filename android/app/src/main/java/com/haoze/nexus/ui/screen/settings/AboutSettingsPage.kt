package com.haoze.nexus.ui.screen.settings

import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Bluetooth
import androidx.compose.material.icons.twotone.BugReport
import androidx.compose.material.icons.twotone.Favorite
import androidx.compose.material.icons.twotone.GraphicEq
import androidx.compose.material.icons.twotone.Info
import androidx.compose.material.icons.twotone.Memory
import androidx.compose.material.icons.twotone.Mic
import androidx.compose.material.icons.twotone.People
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.core.net.toUri
import com.haoze.nexus.BuildConfig
import com.haoze.nexus.R
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import com.haoze.nexus.ui.design.settings.SettingsJumpPageWidget
import com.haoze.nexus.ui.navigation.NexusRoute

private const val PROJECT_REPOSITORY_URL = "https://github.com/haoze-evolluling/Nexus"
private const val BLUKE_REPOSITORY_URL = "https://github.com/arnav-kr/Bluke"
private const val KBSIM_REPOSITORY_URL = "https://github.com/tplai/kbsim"
private const val BAKASU_REPOSITORY_URL = "https://github.com/Baka-SU/BakaSU"
private const val MICYOU_REPOSITORY_URL = "https://github.com/MicYou-Dev/MicYou"
private const val GPL_LICENSE_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

/** 应用信息：应用名称与当前版本。 */
@Composable
fun AboutInfoSettingsPage(onBack: () -> Unit, bottomPadding: Dp) {
    SettingsSubScaffold(
        title = stringResource(R.string.settings_sub_app_info_title),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
        item {
            SegmentedColumn(title = stringResource(R.string.about_info_title)) {
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.Info,
                        title = stringResource(R.string.settings_app_name_label),
                        description = stringResource(R.string.app_name),
                        onClick = {}
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.Info,
                        title = stringResource(R.string.settings_version),
                        description = BuildConfig.VERSION_NAME,
                        onClick = {}
                    )
                }
            }
        }
    }
}

/** 支持与致谢：赞助入口、开源项目与许可信息。 */
@Composable
fun AboutSupportSettingsPage(
    onNavigate: (NexusRoute) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp
) {
    val context = LocalContext.current

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        }
    }

    SettingsSubScaffold(
        title = stringResource(R.string.settings_sub_support_title),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
        item {
            SegmentedColumn(title = stringResource(R.string.about_group_support)) {
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Favorite,
                        title = stringResource(R.string.home_sponsor_title),
                        description = stringResource(R.string.about_section_sponsor_subtitle),
                        onClick = { onNavigate(NexusRoute.Sponsor) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.People,
                        title = stringResource(R.string.home_sponsor_list_title),
                        description = stringResource(R.string.about_section_sponsor_list_subtitle),
                        onClick = { onNavigate(NexusRoute.SponsorList) }
                    )
                }
            }
        }

        item {
            SegmentedColumn(title = stringResource(R.string.about_group_acknowledgements)) {
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Bluetooth,
                        title = stringResource(R.string.about_acknowledgements_bluke_title),
                        description = stringResource(R.string.about_acknowledgements_bluke_desc),
                        onClick = { openUrl(BLUKE_REPOSITORY_URL) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.GraphicEq,
                        title = stringResource(R.string.about_acknowledgements_kbsim_title),
                        description = stringResource(R.string.about_acknowledgements_kbsim_desc),
                        onClick = { openUrl(KBSIM_REPOSITORY_URL) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Memory,
                        title = stringResource(R.string.about_acknowledgements_bakasu_title),
                        description = stringResource(R.string.about_acknowledgements_bakasu_desc),
                        onClick = { openUrl(BAKASU_REPOSITORY_URL) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Mic,
                        title = stringResource(R.string.about_acknowledgements_micyou_title),
                        description = stringResource(R.string.about_acknowledgements_micyou_desc),
                        onClick = { openUrl(MICYOU_REPOSITORY_URL) }
                    )
                }
            }
        }

        item {
            SegmentedColumn(title = stringResource(R.string.about_group_project_license)) {
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.BugReport,
                        title = stringResource(R.string.about_github_repo_title),
                        description = PROJECT_REPOSITORY_URL.removePrefix("https://"),
                        onClick = { openUrl(PROJECT_REPOSITORY_URL) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Info,
                        title = stringResource(R.string.about_license_title),
                        description = stringResource(R.string.about_license_desc),
                        onClick = { openUrl(GPL_LICENSE_URL) }
                    )
                }
            }
        }
    }
}
