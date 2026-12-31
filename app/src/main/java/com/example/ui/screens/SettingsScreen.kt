package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Dataset
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Category
import com.example.model.HotelConstants
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.AvatarInitialCircle
import com.example.ui.components.SimpleDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

private enum class SettingsSubPage { MAIN, CATEGORIES, USERS }

@Composable
fun SettingsScreen(
    profile: UserProfile,
    categories: List<Category>,
    allUsers: List<UserProfile>,
    onSaveCategory: (String?, String, String, String?, Long, () -> Unit) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onUpdateUserAccess: (String, UserRole, String?, Boolean) -> Unit,
    onSeedInitialData: () -> Unit,
    onSignOut: () -> Unit
) {
    var subPage by remember { mutableStateOf(SettingsSubPage.MAIN) }
    val isAdmin = profile.userRole == UserRole.KEPALA_GUDANG

    when (subPage) {
        SettingsSubPage.CATEGORIES -> {
            BackHandler { subPage = SettingsSubPage.MAIN }
            CategoryManagerPage(
                categories = categories,
                onBack = { subPage = SettingsSubPage.MAIN },
                onSaveCategory = onSaveCategory,
                onDeleteCategory = onDeleteCategory
            )
            return
        }
        SettingsSubPage.USERS -> {
            BackHandler { subPage = SettingsSubPage.MAIN }
            UserManagerPage(
                currentUid = profile.uid,
                users = allUsers,
                onBack = { subPage = SettingsSubPage.MAIN },
                onUpdateUserAccess = onUpdateUserAccess
            )
            return
        }
        SettingsSubPage.MAIN -> Unit
    }

    val pendingUsersCount = allUsers.count { !it.active || it.userRole == UserRole.MENUNGGU_VERIFIKASI }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Profile Header Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    AvatarInitialCircle(name = profile.displayName.ifBlank { profile.email })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName.ifBlank { "Staf Hotel" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = profile.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        StatusPill(profile.userRole.labelId, StatusInfo, StatusInfoBg)
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Text(
                    text = "Administrasi Kepala Gudang",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            item {
                SettingsRowCard(
                    icon = Icons.Rounded.Category,
                    title = "Kelola Departemen & Sub-Kategori",
                    subtitle = "${categories.size} sub-kategori aktif",
                    badgeText = null,
                    onClick = { subPage = SettingsSubPage.CATEGORIES }
                )
            }
            item {
                SettingsRowCard(
                    icon = Icons.Rounded.ManageAccounts,
                    title = "Manajemen Pengguna & Verifikasi",
                    subtitle = "${allUsers.size} akun terdaftar",
                    badgeText = if (pendingUsersCount > 0) "$pendingUsersCount menunggu" else null,
                    onClick = { subPage = SettingsSubPage.USERS }
                )
            }
            item {
                SettingsRowCard(
                    icon = Icons.Rounded.Dataset,
                    title = "Isi Data Contoh Awal Hotel",
                    subtitle = "Muat 16 kategori & 19 barang awal jika database kosong",
                    badgeText = null,
                    onClick = onSeedInitialData,
                    modifier = Modifier.testTag("seed_data_settings_button")
                )
            }
        }

        item {
            Text(
                text = "Informasi Hak Akses Peran",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = profile.userRole.shortDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onSignOut,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Keluar Akun", color = StatusDanger)
            }
        }
    }
}

@Composable
private fun SettingsRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (badgeText != null) {
                StatusPill(badgeText, StatusWarning, StatusWarningBg)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryManagerPage(
    categories: List<Category>,
    onBack: () -> Unit,
    onSaveCategory: (String?, String, String, String?, Long, () -> Unit) -> Unit,
    onDeleteCategory: (String) -> Unit
) {
    var editing by remember { mutableStateOf<Category?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Category?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editing = null
                    showSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah Kategori")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                }
                Text("Kelola Departemen & Sub-Kategori", style = MaterialTheme.typography.titleMedium)
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 92.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories, key = { it.id }) { cat ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.department, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(cat.subCategory, style = MaterialTheme.typography.titleSmall)
                                if (!cat.description.isNullOrBlank()) {
                                    Text(cat.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = {
                                editing = cat
                                showSheet = true
                            }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit kategori", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deleting = cat }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus kategori", tint = StatusDanger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var dept by remember { mutableStateOf(editing?.department.orEmpty()) }
        var sub by remember { mutableStateOf(editing?.subCategory.orEmpty()) }
        var desc by remember { mutableStateOf(editing?.description.orEmpty()) }

        ModalBottomSheet(onDismissRequest = { showSheet = false }, sheetState = sheetState) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)
            ) {
                Text(if (editing == null) "Tambah Kategori" else "Edit Kategori", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = dept,
                    onValueChange = { dept = it },
                    label = { Text("Departemen *") },
                    placeholder = { Text("Kitchen / Bar / Housekeeping / Engineering") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sub,
                    onValueChange = { sub = it },
                    label = { Text("Sub-Kategori *") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Deskripsi (opsional)") },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { showSheet = false }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Batal") }
                    Button(
                        enabled = dept.isNotBlank() && sub.isNotBlank(),
                        onClick = {
                            onSaveCategory(
                                editing?.id,
                                dept,
                                sub,
                                desc.takeIf { it.isNotBlank() },
                                editing?.sortOrder ?: (categories.size * 10L + 10L)
                            ) { showSheet = false }
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Simpan") }
                }
            }
        }
    }

    deleting?.let { cat ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus Sub-Kategori?") },
            text = { Text("Hapus \"${cat.subCategory}\" dari departemen ${cat.department}?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteCategory(cat.id)
                    deleting = null
                }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserManagerPage(
    currentUid: String,
    users: List<UserProfile>,
    onBack: () -> Unit,
    onUpdateUserAccess: (String, UserRole, String?, Boolean) -> Unit
) {
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
            }
            Text("Manajemen Pengguna (${users.size})", style = MaterialTheme.typography.titleMedium)
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(users, key = { it.id }) { user ->
                val isSelf = user.uid == currentUid
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (!isSelf) it.clickable { editingUser = user } else it }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        AvatarInitialCircle(name = user.displayName.ifBlank { user.email })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.displayName.ifBlank { "Staf" } + if (isSelf) " (Anda)" else "",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    label = user.userRole.labelId,
                                    fgColor = if (user.userRole == UserRole.MENUNGGU_VERIFIKASI) StatusWarning else StatusInfo,
                                    bgColor = if (user.userRole == UserRole.MENUNGGU_VERIFIKASI) StatusWarningBg else StatusInfoBg
                                )
                                StatusPill(
                                    label = if (user.active) "Aktif" else "Nonaktif",
                                    fgColor = if (user.active) StatusSafe else StatusDanger,
                                    bgColor = if (user.active) StatusSafeBg else StatusDangerBg
                                )
                            }
                        }
                        if (!isSelf) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Atur akses", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    editingUser?.let { user ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var role by remember { mutableStateOf(user.userRole) }
        var dept by remember { mutableStateOf(user.department ?: "Kitchen") }
        var active by remember { mutableStateOf(user.active) }
        val roleLabels = remember { UserRole.entries.map { it.labelId } }

        ModalBottomSheet(onDismissRequest = { editingUser = null }, sheetState = sheetState) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)
            ) {
                Text("Atur Hak Akses Staf", style = MaterialTheme.typography.headlineSmall)
                Text("${user.displayName} • ${user.email}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                SimpleDropdownField(
                    label = "Peran (Role)",
                    selectedValue = role.labelId,
                    options = roleLabels,
                    onSelected = { label ->
                        role = UserRole.entries.firstOrNull { it.labelId == label } ?: UserRole.MENUNGGU_VERIFIKASI
                        if (role != UserRole.MENUNGGU_VERIFIKASI) active = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SimpleDropdownField(
                    label = "Departemen Tugas",
                    selectedValue = dept,
                    options = HotelConstants.DEPARTMENTS_DEFAULT,
                    onSelected = { dept = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Aktifkan Akun", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { editingUser = null }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Batal") }
                    Button(
                        onClick = {
                            onUpdateUserAccess(user.uid, role, dept, active)
                            editingUser = null
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Simpan Akses") }
                }
            }
        }
    }
}
