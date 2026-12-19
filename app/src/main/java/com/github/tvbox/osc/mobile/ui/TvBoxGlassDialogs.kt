package com.github.tvbox.osc.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.github.tvbox.osc.ui.tv.QRCodeGen
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class TvBoxGlassChoice(
    val key: String,
    val title: String,
    val summary: String? = null,
)

@Composable
internal fun TvBoxGlassMessageDialog(
    show: Boolean,
    title: String,
    message: String,
    confirmLabel: String,
    backdrop: Backdrop,
    onConfirm: (() -> Unit)? = null,
    onDismissRequest: () -> Unit,
) {
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        renderInRootScaffold = true,
        title = title,
        summary = message,
    ) {
        GlassDialogButton(
            onClick = onConfirm ?: onDismissRequest,
            modifier = Modifier.fillMaxWidth(),
            role = GlassDialogButtonRole.Primary,
        ) {
            Text(confirmLabel, style = MiuixTheme.textStyles.button)
        }
    }
}

@Composable
internal fun TvBoxGlassConfirmDialog(
    show: Boolean,
    title: String,
    message: String,
    cancelLabel: String,
    confirmLabel: String,
    destructive: Boolean = false,
    backdrop: Backdrop,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        renderInRootScaffold = true,
        title = title,
        summary = message,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassDialogButton(
                onClick = onDismissRequest,
                modifier = Modifier.weight(1f),
            ) {
                Text(cancelLabel, style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                role = if (destructive) {
                    GlassDialogButtonRole.Destructive
                } else {
                    GlassDialogButtonRole.Primary
                },
            ) {
                Text(confirmLabel, style = MiuixTheme.textStyles.button)
            }
        }
    }
}

@Composable
internal fun TvBoxGlassSingleChoiceDialog(
    show: Boolean,
    title: String,
    choices: List<TvBoxGlassChoice>,
    selectedKey: String,
    backdrop: Backdrop,
    onSelected: (String) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismissRequest: () -> Unit,
) {
    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        renderInRootScaffold = true,
        progressiveBlur = true,
        title = title,
        endAction = {
            GlassIconButton(
                onClick = onDismissRequest,
                backdrop = backdrop,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = "关闭",
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    ) { headerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                top = headerPadding.calculateTopPadding(),
                bottom = 24.dp,
            ),
        ) {
            item(key = "single_choice_card") {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    choices.forEach { choice ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButtonPreference(
                                title = choice.title,
                                summary = choice.summary,
                                selected = choice.key == selectedKey,
                                radioButtonLocation = RadioButtonLocation.End,
                                onClick = { onSelected(choice.key) },
                                modifier = if (onDelete == null) Modifier.fillMaxWidth() else {
                                    Modifier.weight(1f)
                                },
                            )
                            onDelete?.let { delete ->
                                IconButton(onClick = { delete(choice.key) }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                        contentDescription = "删除",
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvBoxGlassTextInputDialog(
    show: Boolean,
    title: String,
    summary: String,
    placeholder: String,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    errorMessage: String? = null,
    confirmLabel: String,
    cancelLabel: String,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    password: Boolean = false,
    backdrop: Backdrop,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(show) {
        if (show) {
            withFrameNanos { }
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        renderInRootScaffold = true,
        title = title,
        summary = summary,
    ) {
        Column {
            TextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                label = placeholder,
                useLabelAsPlaceholder = true,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (password) KeyboardType.Password else KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
                visualTransformation = if (password) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                keyboardActions = KeyboardActions(onDone = { onConfirm() }),
            )
            errorMessage?.let { error ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = error,
                    modifier = Modifier.fillMaxWidth(),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (secondaryLabel != null && onSecondary != null) {
                    GlassDialogButton(
                        onClick = onSecondary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(secondaryLabel, style = MiuixTheme.textStyles.button)
                    }
                } else {
                    GlassDialogButton(
                        onClick = onDismissRequest,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(cancelLabel, style = MiuixTheme.textStyles.button)
                    }
                }
                GlassDialogButton(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(confirmLabel, style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

/**
 * Clean Miuix configuration dialog: VOD & Live inputs with inline secondary actions,
 * optional LAN QR push card, and Cancel / Confirm primary actions.
 */
@Composable
internal fun TvBoxGlassApiDialog(
    show: Boolean,
    title: String,
    vodValue: TextFieldValue,
    liveValue: TextFieldValue,
    controlAddress: String,
    onVodValueChange: (TextFieldValue) -> Unit,
    onLiveValueChange: (TextFieldValue) -> Unit,
    onOpenVodHistory: () -> Unit,
    onPickLocalVod: () -> Unit,
    onPickLocalLive: () -> Unit,
    onOpenLiveHistory: () -> Unit,
    confirmLabel: String,
    cancelLabel: String,
    backdrop: Backdrop,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val liveFocusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()

    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        renderInRootScaffold = true,
        title = title,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "点播接口",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "点播历史",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onOpenVodHistory)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            Text(
                                text = "导入本地文件",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onPickLocalVod)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    TextField(
                        value = vodValue,
                        onValueChange = onVodValueChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = "输入点播配置地址",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(onNext = {
                            liveFocusRequester.requestFocus()
                        }),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "直播接口",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "直播历史",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onOpenLiveHistory)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            Text(
                                text = "导入本地文件",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onPickLocalLive)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    TextField(
                        value = liveValue,
                        onValueChange = onLiveValueChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(liveFocusRequester),
                        label = "留空则随点播配置同步",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { onConfirm() }),
                    )
                }

                if (controlAddress.isNotBlank()) {
                    val pushUrl = "${controlAddress}api.html"
                    val qrBitmap = remember(pushUrl) {
                        runCatching { QRCodeGen.generateBitmap(pushUrl, 320, 320, 1) }.getOrNull()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                            .clickable {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("tvbox_api_push", pushUrl))
                                Toast.makeText(context, "已复制推送地址", Toast.LENGTH_SHORT).show()
                            }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (qrBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .padding(5.dp)
                                    .background(Color.Black),
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "扫码推送配置",
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "扫码或浏览器推送",
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = pushUrl,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                text = "点击复制推送地址",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(cancelLabel, style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(confirmLabel, style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

@Composable
internal fun TvBoxGlassBackupDialog(
    show: Boolean,
    backups: List<String>,
    hasStoragePermission: Boolean,
    backdrop: Backdrop,
    onCreateBackup: () -> Unit,
    onRestoreBackup: (String) -> Unit,
    onDeleteBackup: (String) -> Unit,
    onRequestStoragePermission: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        renderInRootScaffold = true,
        progressiveBlur = true,
        title = "数据备份与恢复",
        endAction = {
            GlassIconButton(
                onClick = onDismissRequest,
                backdrop = backdrop,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = "关闭",
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    ) { headerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = headerPadding.calculateTopPadding(), bottom = 20.dp),
        ) {
            Text(
                text = "目录：/tvbox_backup/（点击条目恢复并重启）",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (backups.isEmpty()) {
                Text(
                    text = if (hasStoragePermission) {
                        "暂无本地备份，点击下方“立即备份”创建。"
                    } else {
                        "需要存储权限以读写 /tvbox_backup/ 目录。"
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                    ) {
                    items(backups, key = { it }) { dirName ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArrowPreference(
                                title = dirName,
                                summary = "点击恢复此备份",
                                onClick = { onRestoreBackup(dirName) },
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onDeleteBackup(dirName) }) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                    contentDescription = "删除备份",
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                )
                            }
                        }
                    }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!hasStoragePermission) {
                    GlassDialogButton(
                        onClick = onRequestStoragePermission,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("授予权限", style = MiuixTheme.textStyles.button)
                    }
                } else {
                    GlassDialogButton(
                        onClick = onDismissRequest,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("关闭", style = MiuixTheme.textStyles.button)
                    }
                }
                GlassDialogButton(
                    onClick = onCreateBackup,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text("立即备份", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

@Composable
internal fun TvBoxGlassMultiChoiceDialog(
    show: Boolean,
    title: String,
    choices: List<TvBoxGlassChoice>,
    initialSelectedKeys: Set<String>,
    backdrop: Backdrop,
    onConfirm: (Set<String>) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val draftKeys = androidx.compose.runtime.remember(show, initialSelectedKeys) {
        androidx.compose.runtime.mutableStateOf(initialSelectedKeys)
    }
    val allSelected = choices.isNotEmpty() && draftKeys.value.size == choices.size

    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        renderInRootScaffold = true,
        title = title,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
            ) {
                items(choices, key = { it.key }) { choice ->
                    val checked = draftKeys.value.contains(choice.key)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                draftKeys.value = if (checked) {
                                    draftKeys.value - choice.key
                                } else {
                                    draftKeys.value + choice.key
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(
                            state = if (checked) ToggleableState.On else ToggleableState.Off,
                            onClick = null,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = choice.title,
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            choice.summary?.takeIf { it.isNotBlank() }?.let { summary ->
                                Text(
                                    text = summary,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassDialogButton(
                    onClick = {
                        draftKeys.value = if (allSelected) {
                            emptySet()
                        } else {
                            choices.mapTo(linkedSetOf()) { it.key }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (allSelected) "全不选" else "全选", style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = {
                        onConfirm(draftKeys.value)
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text("确定", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}
