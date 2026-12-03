package com.haoze.nexus.ui.screen.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Bluetooth
import androidx.compose.material.icons.twotone.BugReport
import androidx.compose.material.icons.twotone.Favorite
import androidx.compose.material.icons.twotone.GraphicEq
import androidx.compose.material.icons.twotone.Info
import androidx.compose.material.icons.twotone.People
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.haoze.nexus.BuildConfig
import com.haoze.nexus.R
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import com.haoze.nexus.ui.design.settings.SettingsJumpPageWidget
import com.haoze.nexus.ui.navigation.NexusRoute

private const val PROJECT_REPOSITORY_URL = "https://github.com/haoze-evolluling/Nexus"
private const val BLUKE_REPOSITORY_URL = "https://github.com/arnav-kr/Bluke"
private const val KBSIM_REPOSITORY_URL = "https://github.com/tplai/kbsim"
private const val GPL_LICENSE_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

/** 版本、开源致谢与项目支持入口。 */
@Composable
fun AboutSettingsPage(
    onNavigate: (NexusRoute) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp
) {
    val context = LocalContext.current
    val versionName = BuildConfig.VERSION_NAME

    SettingsSubScaffold(
        title = stringResource(R.string.settings_category_about),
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
                        description = versionName,
                        onClick = {}
                    )
                }
            }
        }
        item {
            SegmentedColumn(title = stringResource(R.string.settings_group_about)) {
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
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.BugReport,
                        title = stringResource(R.string.about_github_repo_title),
                        description = PROJECT_REPOSITORY_URL.removePrefix("https://"),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(PROJECT_REPOSITORY_URL))
                                )
                            }
                        }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Bluetooth,
                        title = stringResource(R.string.about_acknowledgements_bluke_title),
                        description = stringResource(R.string.about_acknowledgements_bluke_desc),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(BLUKE_REPOSITORY_URL))
                                )
                            }
                        }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.GraphicEq,
                        title = stringResource(R.string.about_acknowledgements_kbsim_title),
                        description = stringResource(R.string.about_acknowledgements_kbsim_desc),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(KBSIM_REPOSITORY_URL))
                                )
                            }
                        }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Info,
                        title = stringResource(R.string.about_license_title),
                        description = stringResource(R.string.about_license_desc),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(GPL_LICENSE_URL))
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}
