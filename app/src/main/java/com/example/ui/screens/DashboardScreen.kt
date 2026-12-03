package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.KpiTile
import com.example.ui.components.SoftQuickActionTile
import com.example.ui.components.StatusPill
import com.example.ui.components.formatSoum
import com.example.ui.components.softNeumorphic
import com.example.ui.theme.FrostCyanGlow
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueDark
import com.example.ui.theme.SecondarySky
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TertiaryIndigo
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.adaptiveBlueAccent
import com.example.ui.viewmodel.SessionData
import java.util.Locale

enum class MenuDestination(
    val route: String,
    val titleUz: String,
    val subtitleUz: String,
    val icon: ImageVector,
    val accent: Color
) {
    ADMIN_PANEL("admin_panel", "Admin paneli", "Ustozlar va kodlar", Icons.Default.AdminPanelSettings, PrimaryBlueDark),
    STUDENTS("students", "O'quvchilar", "Ro'yxat va profillar", Icons.Default.People, PrimaryBlue),
    GROUPS("groups", "Guruhlar", "Jadval va fanlar", Icons.Default.Groups, SecondarySky),
    ATTENDANCE("attendance", "Davomat", "Kunlik nazorat", Icons.AutoMirrored.Filled.FactCheck, SuccessGreen),
    HOMEWORK("homework", "Vazifalar", "Tayyorgarlik 0-100", Icons.AutoMirrored.Filled.Assignment, WarningAmber),
    TESTS("tests", "Testlar", "Yaratish va onlayn", Icons.Default.Quiz, TertiaryIndigo),
    OMR("omr", "OMR tekshirish", "Kamera skaneri", Icons.Default.DocumentScanner, PrimaryBlueDark),
    RASCH("rasch", "Rasch tahlili", "1PL IRT statistika", Icons.Default.Analytics, SecondarySky),
    PAYMENTS("payments", "To'lovlar", "Oylik va qarzdorlik", Icons.Default.Payments, SuccessGreen),
    REPORTS("reports", "Hisobotlar", "Excel va PDF eksport", Icons.Default.Assessment, PrimaryBlue),
    SETTINGS("settings", "Sozlamalar", "Foizlar va zaxira", Icons.Default.Settings, TertiaryIndigo)
}

@Composable
fun DashboardScreen(
    data: SessionData,
    onNavigateMenu: (MenuDestination) -> Unit
) {
    val dash = data.dashboard

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Winter Icy-Blue Luminous Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .softNeumorphic(cornerRadius = 24.dp, accentGlow = FrostCyanGlow)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_academy),
                    contentDescription = "Bosh sahifa banneri",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    PrimaryBlueDark.copy(alpha = 0.90f),
                                    PrimaryBlue.copy(alpha = 0.80f),
                                    SecondarySky.copy(alpha = 0.72f)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = data.center.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${data.profile.displayName} • ${data.profile.roleEnum().labelUz}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                            StatusPill(
                                text = data.profile.roleEnum().labelUz,
                                containerColor = Color.White.copy(alpha = 0.24f),
                                contentColor = Color.White
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Umumiy qarzdorlik",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                                Text(
                                    text = formatSoum(dash.totalDebtAmount),
                                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onNavigateMenu(MenuDestination.OMR) }
                                    .testTag("hero_omr_quick_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DocumentScanner,
                                        contentDescription = "OMR skaner",
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "OMR Skaner",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PrimaryBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Role Banner: Admin Panel Entry or Teacher Scope Banner
        item {
            if (data.isAdmin) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigateMenu(MenuDestination.ADMIN_PANEL) }
                        .testTag("dashboard_admin_panel_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(PrimaryBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Admin Paneli • O'qituvchilar (${data.teachers.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Login va kod yaratish, huquqlar, KPI va oylik ish haqini boshqaring",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(text = "Ochish", containerColor = PrimaryBlue, contentColor = Color.White)
                    }
                }
            } else {
                val tRec = data.myTeacherRecord
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SecondarySky),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.School, contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "O'qituvchi paneli • ${tRec?.subject ?: data.profile.subject}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sizga biriktirilgan ${data.groups.size} ta guruh va ${data.students.size} nafar o'quvchi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Tezkor amallar (Quick Actions Soft UI Row)
        item {
            Text(
                text = "Tezkor amallar",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SoftQuickActionTile(
                    label = "Davomat",
                    icon = Icons.AutoMirrored.Filled.FactCheck,
                    accentColor = SuccessGreen,
                    onClick = { onNavigateMenu(MenuDestination.ATTENDANCE) },
                    modifier = Modifier.weight(1f).testTag("quick_attendance")
                )
                SoftQuickActionTile(
                    label = "OMR skaner",
                    icon = Icons.Default.DocumentScanner,
                    accentColor = PrimaryBlue,
                    onClick = { onNavigateMenu(MenuDestination.OMR) },
                    modifier = Modifier.weight(1f).testTag("quick_omr")
                )
                SoftQuickActionTile(
                    label = if (data.isAdmin) "Admin" else "To'lov",
                    icon = if (data.isAdmin) Icons.Default.AdminPanelSettings else Icons.Default.Payments,
                    accentColor = if (data.isAdmin) PrimaryBlueDark else SecondarySky,
                    onClick = {
                        onNavigateMenu(if (data.isAdmin) MenuDestination.ADMIN_PANEL else MenuDestination.PAYMENTS)
                    },
                    modifier = Modifier.weight(1f).testTag("quick_payment")
                )
            }
        }

        // 6 Required Dashboard KPIs (Soft UI 3D Tiles)
        item {
            Text(
                text = "Asosiy ko'rsatkichlar",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiTile(
                        label = "Jami o'quvchilar",
                        value = "${dash.totalStudents} nafar",
                        icon = Icons.Default.People,
                        accentColor = PrimaryBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Jami testlar",
                        value = "${dash.totalTests} ta",
                        icon = Icons.Default.Quiz,
                        accentColor = TertiaryIndigo,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiTile(
                        label = "O'rtacha natija",
                        value = String.format(Locale.US, "%.1f%%", dash.averageTestScore),
                        icon = Icons.Default.Analytics,
                        accentColor = SecondarySky,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Bugungi davomat",
                        value = String.format(Locale.US, "%.0f%%", dash.todayAttendancePercent),
                        icon = Icons.AutoMirrored.Filled.FactCheck,
                        accentColor = SuccessGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiTile(
                        label = "Bajarilgan vazifalar",
                        value = String.format(Locale.US, "%.0f%%", dash.completedHomeworkPercent),
                        icon = Icons.Default.CheckCircle,
                        accentColor = WarningAmber,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Umumiy reyting",
                        value = String.format(Locale.US, "%.1f ball", dash.averageOverallRating),
                        icon = Icons.Default.EmojiEvents,
                        accentColor = PrimaryBlueDark,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Main Menu Sections (Soft UI Neumorphic Cards)
        item {
            Text(
                text = "Bosh menyu bo'limlari",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            val items = if (data.isAdmin) {
                MenuDestination.entries
            } else {
                MenuDestination.entries.filter { dest ->
                    dest != MenuDestination.ADMIN_PANEL &&
                        (dest != MenuDestination.PAYMENTS || data.myTeacherRecord?.canManagePayments != false)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { dest ->
                            MenuGridCard(
                                dest = dest,
                                onClick = { onNavigateMenu(dest) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuGridCard(
    dest: MenuDestination,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedAccent = adaptiveBlueAccent(dest.accent)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "menu_card_scale"
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .softNeumorphic(cornerRadius = 20.dp, pressed = isPressed, accentGlow = resolvedAccent)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = resolvedAccent.copy(alpha = 0.16f)),
                onClick = onClick
            )
            .testTag("menu_${dest.route}")
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(resolvedAccent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = dest.icon,
                contentDescription = dest.titleUz,
                tint = resolvedAccent,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dest.titleUz,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dest.subtitleUz,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
