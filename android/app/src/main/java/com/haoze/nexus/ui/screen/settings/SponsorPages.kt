package com.haoze.nexus.ui.screen.settings

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoze.nexus.R
import com.haoze.nexus.ui.compose.RecognitionAvatarState
import com.haoze.nexus.ui.compose.RecognitionMember
import com.haoze.nexus.ui.compose.RecognitionMembersConfiguration
import com.haoze.nexus.ui.compose.RecognitionMembersRepository
import com.haoze.nexus.ui.compose.rememberRecognitionAvatarLoader
import com.haoze.nexus.ui.design.component.LocalSnackbarHost
import com.haoze.nexus.ui.design.component.NexusPageScaffold
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SponsorSettingsPage(
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    NexusPageScaffold(
        title = stringResource(R.string.home_sponsor_title),
        onBack = onBack,
        bottomPadding = bottomPadding,
        scrollBehavior = scrollBehavior
    ) { padding ->
        LazyColumn(
            modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 16.dp
            )
        ) {
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(
                        text = stringResource(R.string.sponsor_card_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.sponsor_card_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PaymentQrCode(
                            drawableRes = R.drawable.alipay_code,
                            label = stringResource(R.string.sponsor_alipay),
                            modifier = Modifier.weight(1f)
                        )
                        PaymentQrCode(
                            drawableRes = R.drawable.wechatpay_code,
                            label = stringResource(R.string.sponsor_wechat),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.sponsor_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.sponsor_group_help)) {
                    item { SupportNoteRow(stringResource(R.string.sponsor_help_item1)) }
                    item { SupportNoteRow(stringResource(R.string.sponsor_help_item2)) }
                    item { SupportNoteRow(stringResource(R.string.sponsor_help_item3)) }
                }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.sponsor_group_other_help)) {
                    item { SupportNoteRow(stringResource(R.string.sponsor_other_item1)) }
                    item { SupportNoteRow(stringResource(R.string.sponsor_other_item2)) }
                    item { SupportNoteRow(stringResource(R.string.sponsor_other_item3)) }
                    item { SupportNoteRow(stringResource(R.string.sponsor_other_item4)) }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.sponsor_footer_thanks),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                )
            }
        }
    }
}

@Composable
private fun PaymentQrCode(drawableRes: Int, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceBright
        ) {
            Image(
                painter = painterResource(drawableRes),
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(10.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SupportNoteRow(text: String) {
    SettingsBaseWidget(
        iconPlaceholder = false,
        title = text,
        titleStyle = MaterialTheme.typography.bodyLarge,
        onClick = null
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SponsorListSettingsPage(
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = LocalSnackbarHost.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var configuration by remember { mutableStateOf<RecognitionMembersConfiguration?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var newestFirst by remember { mutableStateOf(false) }

    val sponsors = configuration?.sponsors.orEmpty()
    val avatarLoader = rememberRecognitionAvatarLoader(sponsors)
    val displayedSponsors = if (newestFirst) sponsors.asReversed() else sponsors

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    LaunchedEffect(context.applicationContext) {
        val cached = RecognitionMembersRepository.loadCached(context.applicationContext)
        configuration = cached
        if (cached != null) isLoading = false
        runCatching { RecognitionMembersRepository.refresh(context.applicationContext) }
            .onSuccess { if (it != null) configuration = it }
            .onFailure { error ->
                showMessage(context.getString(R.string.sponsor_list_copy_failed, error.message.orEmpty()))
            }
        isLoading = false
    }

    NexusPageScaffold(
        title = stringResource(R.string.home_sponsor_list_title),
        onBack = onBack,
        snackbarHostState = snackbarHostState,
        actions = {
            IconButton(
                enabled = !avatarLoader.isRefreshing,
                onClick = {
                    scope.launch {
                        val refreshed = runCatching {
                            RecognitionMembersRepository.refresh(context.applicationContext)
                        }.getOrElse { error ->
                            showMessage(
                                context.getString(R.string.sponsor_list_copy_failed, error.message.orEmpty())
                            )
                            return@launch
                        }
                        if (refreshed != null) {
                            configuration = refreshed
                            showMessage(context.getString(R.string.sponsor_list_avatar_syncing))
                            return@launch
                        }
                        val result = avatarLoader.retryMissingOrFailed()
                        showMessage(
                            when {
                                result.refreshedCount == 0 && result.failedCount == 0 ->
                                    context.getString(R.string.sponsor_list_avatar_cached)
                                result.failedCount == 0 ->
                                    context.getString(
                                        R.string.sponsor_list_avatar_refreshed_all,
                                        result.refreshedCount
                                    )
                                else ->
                                    context.getString(
                                        R.string.sponsor_list_avatar_refreshed_partial,
                                        result.refreshedCount,
                                        result.failedCount
                                    )
                            }
                        )
                    }
                }
            ) {
                if (avatarLoader.isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.padding(10.dp))
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.sponsor_list_refresh_avatars)
                    )
                }
            }
            IconButton(onClick = {
                newestFirst = !newestFirst
                showMessage(
                    context.getString(
                        if (newestFirst) R.string.sponsor_list_sort_newest else R.string.sponsor_list_sort_oldest
                    )
                )
            }) {
                Icon(
                    imageVector = Icons.Default.SwapVert,
                    contentDescription = if (newestFirst) {
                        stringResource(R.string.sponsor_list_sort_desc)
                    } else {
                        stringResource(R.string.sponsor_list_sort_asc)
                    }
                )
            }
        },
        bottomPadding = bottomPadding,
        scrollBehavior = scrollBehavior
    ) { padding ->
        LazyColumn(
            modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 16.dp
            )
        ) {
            item {
                Text(
                    text = stringResource(R.string.sponsor_list_banner_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            if (isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.home_sponsor_list_title)) {
                    if (displayedSponsors.isEmpty()) {
                        item {
                            SettingsBaseWidget(
                                iconPlaceholder = false,
                                title = stringResource(R.string.sponsor_list_empty),
                                titleStyle = MaterialTheme.typography.bodyMedium,
                                onClick = null
                            )
                        }
                    } else {
                        displayedSponsors.forEach { member ->
                            item(key = member.name) {
                                SupporterRow(
                                    member = member,
                                    avatarState = member.avatarFileName?.let(avatarLoader.states::get)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SupporterRow(member: RecognitionMember, avatarState: RecognitionAvatarState?) {
    val avatarFile = (avatarState as? RecognitionAvatarState.Available)?.file
    val avatar = remember(avatarFile) {
        avatarFile?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() }
    }

    SettingsBaseWidget(
        iconPlaceholder = false,
        leadingContent = {
            if (member.avatarFileName == null) {
                Image(
                    painter = painterResource(R.drawable.default_avatar),
                    contentDescription = stringResource(R.string.sponsor_list_avatar_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                )
            } else if (avatar != null) {
                Image(
                    bitmap = avatar,
                    contentDescription = stringResource(R.string.sponsor_list_avatar_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                )
            }
        },
        title = member.name,
        description = member.acknowledgement,
        onClick = null
    )
}
