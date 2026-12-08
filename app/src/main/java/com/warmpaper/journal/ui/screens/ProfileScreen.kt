package com.warmpaper.journal.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.warmpaper.journal.model.TrashItem
import com.warmpaper.journal.model.TrashType
import com.warmpaper.journal.model.UserProfile
import com.warmpaper.journal.ui.theme.WarmColors

@Composable
fun ProfileScreen(
    profile: UserProfile,
    trashItems: List<TrashItem>,
    onUpdateProfile: (String, String, String) -> Unit,
    onRestoreTrash: (String) -> Unit,
    onPermanentDeleteTrash: (String) -> Unit,
    onClearAllTrash: () -> Unit,
    onShowToast: (String) -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmColors.CanvasCream),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Account Info Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WarmColors.SurfaceWhite,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AsyncImage(
                                model = profile.avatarUrl,
                                contentDescription = "${profile.name} 的头像",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(WarmColors.SurfaceContainerHigh)
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = profile.name,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1D1C15),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = WarmColors.AmberSoft.copy(alpha = 0.5f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WorkspacePremium,
                                            contentDescription = null,
                                            tint = Color(0xFF6C5000),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = profile.badge,
                                            fontSize = 11.sp,
                                            color = Color(0xFF6C5000),
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "ID: ${profile.handle}",
                                    fontSize = 12.sp,
                                    color = WarmColors.Secondary
                                )
                            }
                        }

                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(WarmColors.SurfaceContainerLow)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "编辑资料",
                                tint = WarmColors.Primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = WarmColors.SurfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FormatQuote,
                                contentDescription = null,
                                tint = WarmColors.Primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = profile.motto,
                                fontSize = 12.sp,
                                fontStyle = FontStyle.Italic,
                                color = Color(0xFF4F453C),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showSecurityDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = WarmColors.SurfaceContainerLow,
                                contentColor = WarmColors.Primary
                            ),
                            border = null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "账号安全", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }

                        Button(
                            onClick = { showEditDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "编辑资料", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        // 30-Day Trash Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WarmColors.SurfaceWhite,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(WarmColors.SurfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = null,
                                    tint = WarmColors.Primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "30天回收站",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1D1C15)
                                )
                                Text(
                                    text = "已删除内容保留30天，逾期永久清除",
                                    fontSize = 12.sp,
                                    color = WarmColors.Secondary
                                )
                            }
                        }

                        if (trashItems.isNotEmpty()) {
                            Surface(
                                shape = CircleShape,
                                color = WarmColors.SurfaceContainer,
                                onClick = onClearAllTrash
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoDelete,
                                        contentDescription = null,
                                        tint = WarmColors.Secondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "全部清空",
                                        fontSize = 11.sp,
                                        color = WarmColors.Secondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    if (trashItems.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(WarmColors.SurfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Recycling,
                                    contentDescription = null,
                                    tint = WarmColors.Secondary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = "回收站干干净净",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1D1C15)
                            )
                            Text(
                                text = "最近30天内没有被移入废纸篓的内容",
                                fontSize = 12.sp,
                                color = WarmColors.Secondary
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            trashItems.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = WarmColors.SurfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(WarmColors.SurfaceContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (item.type == TrashType.JOURNAL) Icons.Outlined.AutoStories else Icons.Outlined.Checklist,
                                                    contentDescription = null,
                                                    tint = WarmColors.Primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.title,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFF1D1C15),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${if (item.type == TrashType.JOURNAL) "日记" else "待办"} · 剩余 ${item.daysLeft} 天",
                                                    fontSize = 12.sp,
                                                    color = WarmColors.Secondary
                                                )
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            IconButton(
                                                onClick = { onRestoreTrash(item.id) },
                                                modifier = Modifier.size(32.dp).clip(CircleShape).background(Color.White)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Replay,
                                                    contentDescription = "恢复",
                                                    tint = WarmColors.Primary,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onPermanentDeleteTrash(item.id) },
                                                modifier = Modifier.size(32.dp).clip(CircleShape).background(Color.White)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Delete,
                                                    contentDescription = "永久删除",
                                                    tint = WarmColors.Secondary,
                                                    modifier = Modifier.size(17.dp)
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
        }

        item { Spacer(modifier = Modifier.height(48.dp)) }
    }

    if (showEditDialog) {
        var nameInput by remember { mutableStateOf(profile.name) }
        var handleInput by remember { mutableStateOf(profile.handle) }
        var mottoInput by remember { mutableStateOf(profile.motto) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("编辑个人资料", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("手账昵称") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { handleInput = it },
                        label = { Text("手账 ID") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mottoInput,
                        onValueChange = { mottoInput = it },
                        label = { Text("个人签名") },
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            onUpdateProfile(nameInput.trim(), handleInput.trim(), mottoInput.trim())
                            showEditDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                ) {
                    Text("确认保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("取消", color = WarmColors.TextSecondary)
                }
            }
        )
    }

    if (showSecurityDialog) {
        var privacyLock by remember { mutableStateOf(true) }
        var autoBackup by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showSecurityDialog = false },
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("账号安全与隐私保护", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFE8F5E9)) {
                        Text(
                            text = "安全状态良好：本地存储加密已开启",
                            fontSize = 12.sp,
                            color = Color(0xFF1E5627),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("手账私密锁保护", fontSize = 13.sp)
                        Switch(
                            checked = privacyLock,
                            onCheckedChange = {
                                privacyLock = it
                                onShowToast(if (it) "已开启手账私密锁" else "已关闭手账私密锁")
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("本地自动备份", fontSize = 13.sp)
                        Switch(
                            checked = autoBackup,
                            onCheckedChange = {
                                autoBackup = it
                                onShowToast(if (it) "已开启实时自动备份" else "已暂停实时自动备份")
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showSecurityDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                ) {
                    Text("完成")
                }
            }
        )
    }
}
