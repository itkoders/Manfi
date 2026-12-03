package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.viewmodel.SessionData
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaschAnalysisScreen(
    data: SessionData,
    onSelectTest: (String) -> Unit
) {
    val analysis = data.selectedRaschAnalysis
    var testMenuOpen by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("1PL IRT Rasch Statistik Tahlili (JMLE)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                if (data.tests.isEmpty()) {
                    Text("Tahlil qilish uchun test yarating.", style = MaterialTheme.typography.bodySmall)
                } else {
                    val activeTest = data.tests.firstOrNull { it.id == analysis?.testId } ?: data.tests.first()
                    ExposedDropdownMenuBox(expanded = testMenuOpen, onExpandedChange = { testMenuOpen = !testMenuOpen }) {
                        OutlinedTextField(
                            value = activeTest.title,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Tahlil qilinadigan test") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = testMenuOpen) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = testMenuOpen, onDismissRequest = { testMenuOpen = false }) {
                            data.tests.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text("${t.title} (${t.questionCount} savol)") },
                                    onClick = { onSelectTest(t.id); testMenuOpen = false }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (analysis == null) {
            item {
                EmptyStateCard(
                    title = "Rasch tahlili mavjud emas",
                    subtitle = "Test va topshiriqlar kiritilgandan so'ng Theta, Difficulty va MNSQ hisoblanadi."
                )
            }
        } else {
            // Reliability & Calibration Warnings
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            text = if (analysis.isReliable) "Statistik ishonchli" else "Ma'lumot yetarli emas",
                            containerColor = if (analysis.isReliable) SuccessContainer else WarningContainer,
                            contentColor = if (analysis.isReliable) SuccessGreen else WarningAmber
                        )
                        StatusPill(
                            text = if (analysis.isCalibratedOnCommonScale) "Umumiy shkala (Anchor)" else "Kalibrlanmagan",
                            containerColor = if (analysis.isCalibratedOnCommonScale) PrimaryContainerBlue else ErrorContainer,
                            contentColor = if (analysis.isCalibratedOnCommonScale) PrimaryBlue else ErrorRed
                        )
                    }
                    if (analysis.warnings.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        analysis.warnings.forEach { warn ->
                            Surface(
                                color = WarningContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber)
                                    Spacer(Modifier.width(8.dp))
                                    Text(warn, style = MaterialTheme.typography.bodySmall, color = WarningAmber)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "JMLE iteratsiyalar: ${analysis.iterationsUsed}",
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Person Abilities (Theta)
            item {
                Text("O'quvchilarning qobiliyati (Theta)", style = MaterialTheme.typography.titleMedium)
            }
            if (analysis.persons.isEmpty()) {
                item {
                    Text("Ushbu test bo'yicha hali topshiriqlar yo'q.", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                items(analysis.persons, key = { it.studentId }) { p ->
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Natija: ${p.rawScore}/${p.totalItems} • ${p.abilityLevelUz}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = String.format(Locale.US, "θ = %.2f", p.theta),
                                containerColor = PrimaryContainerBlue,
                                contentColor = PrimaryBlue
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                "SE: %.2f  |  Infit MNSQ: %.2f  |  Outfit MNSQ: %.2f%s",
                                p.standardError,
                                p.infitMnsq,
                                p.outfitMnsq,
                                if (p.extremeScore) "  |  Ekstremal ball" else ""
                            ),
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle)
                        )
                    }
                }
            }

            // Item Difficulty & Fit
            item {
                Spacer(Modifier.height(4.dp))
                Text("Savollarning qiyinlik va moslik tahlili", style = MaterialTheme.typography.titleMedium)
            }
            items(analysis.items, key = { it.questionIndex }) { itemMetric ->
                val fitOk = itemMetric.fitStatusUz.startsWith("Mos (")
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${itemMetric.questionIndex}-savol: ${itemMetric.questionText.take(60)}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "To'g'ri yechganlar: %.0f%%  •  SE: %.2f%s",
                                    itemMetric.correctRatio * 100.0,
                                    itemMetric.standardError,
                                    if (itemMetric.isAnchored) "  •  Anchor: ${itemMetric.anchorId}" else ""
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = String.format(Locale.US, "b = %.2f", itemMetric.difficulty),
                            containerColor = PrimaryContainerBlue,
                            contentColor = PrimaryBlue
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = String.format(Locale.US, "Infit: %.2f  |  Outfit: %.2f", itemMetric.infitMnsq, itemMetric.outfitMnsq),
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle)
                        )
                        StatusPill(
                            text = itemMetric.fitStatusUz,
                            containerColor = if (fitOk) SuccessContainer else WarningContainer,
                            contentColor = if (fitOk) SuccessGreen else WarningAmber
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RankingScreen(
    data: SessionData,
    onOpenStudent: (String) -> Unit
) {
    val ranked = data.studentAnalytics.sortedByDescending { it.overallRatingScore }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Umumiy rivojlanish reytingi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Vaznlar: Test ${data.center.testWeight}% • Davomat ${data.center.attendanceWeight}% • Uy vazifasi ${data.center.homeworkWeight}%. Akademik Rasch Theta alohida ko'rsatiladi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (ranked.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Reyting jadvali bo'sh",
                    subtitle = "O'quvchilar va natijalar qo'shilganda reyting avtomatik hisoblanadi."
                )
            }
        } else {
            itemsIndexed(ranked, key = { _, it -> it.student.id }) { idx, item ->
                CleanCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenStudent(item.student.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = when (idx) {
                                    0 -> WarningAmber
                                    1 -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${idx + 1}. ${item.student.fullName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${item.student.groupName} • ${item.raschLevelUz}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            text = String.format(Locale.US, "%.1f ball", item.overallRatingScore),
                            containerColor = PrimaryContainerBlue,
                            contentColor = PrimaryBlue
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(String.format(Locale.US, "Test: %.1f%%", item.averageTestPercent), style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle))
                        Text(String.format(Locale.US, "Davomat: %.0f%%", item.attendancePercent), style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle))
                        Text(String.format(Locale.US, "Vazifa: %.0f%%", item.homeworkCompletionPercent), style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle))
                        Text(
                            text = "Theta: ${item.raschTheta?.let { String.format(Locale.US, "%.2f", it) } ?: "—"}",
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
