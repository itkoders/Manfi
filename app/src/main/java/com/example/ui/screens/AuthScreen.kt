package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CleanCard
import com.example.ui.components.WinterFrostBackdrop
import com.example.ui.components.softNeumorphic
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.FrostCyanGlow
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueDark
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch

private enum class AuthEntryMode(
    val titleUz: String,
    val subtitleUz: String,
    val imageRes: Int
) {
    ADMIN_CENTER(
        titleUz = "Admin",
        subtitleUz = "Markaz boshqaruvi",
        imageRes = R.drawable.img_auth_hero
    ),
    TEACHER_CODE(
        titleUz = "O‘qituvchi",
        subtitleUz = "Login va kod",
        imageRes = R.drawable.img_auth_teacher
    ),
    PARENT_PORTAL(
        titleUz = "Ota-ona",
        subtitleUz = "Natija va to‘lov",
        imageRes = R.drawable.img_auth_parent
    )
}

@Composable
fun AuthScreen(
    onBeforeTeacherSignIn: suspend () -> Unit = {},
    onAuthSuccess: () -> Unit,
    onParentAuthFlowStateChanged: (Boolean) -> Unit = {},
    onVerifyAdminCode: suspend (code: String, createNewCenterName: String?) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onVerifyParentPortal: suspend (login: String, code: String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onVerifyTeacherInvite: suspend (login: String, code: String) -> Result<Unit> = { _, _ -> Result.success(Unit) }
) {
    val scope = rememberCoroutineScope()

    var entryMode by remember { mutableStateOf(AuthEntryMode.ADMIN_CENTER) }
    var adminCode by remember { mutableStateOf("") }
    var adminCodeVisible by remember { mutableStateOf(false) }
    var isNewCenterMode by remember { mutableStateOf(false) }
    var newCenterName by remember { mutableStateOf("") }
    var teacherLogin by remember { mutableStateOf("") }
    var teacherCode by remember { mutableStateOf("") }
    var parentLogin by remember { mutableStateOf("") }
    var parentCode by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    WinterFrostBackdrop(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.Center),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Illustrated Soft-UI Frost Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
                    .softNeumorphic(cornerRadius = 28.dp, accentGlow = FrostCyanGlow)
                    .clip(RoundedCornerShape(28.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_auth_hero),
                    contentDescription = "Ta'lim Nazorati markaziy tasviri",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    PrimaryBlueDark.copy(alpha = 0.14f),
                                    PrimaryBlue.copy(alpha = 0.56f),
                                    PrimaryBlueDark.copy(alpha = 0.92f)
                                )
                            )
                        )
                        .padding(20.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column {
                        Surface(
                            color = Color.White.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    Icons.Default.School,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "O‘quv markazlari va repetitorlar uchun",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "TA'LIM NAZORATI",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Testlar, davomat, uy vazifalari va oylik to‘lovlarni oson nazorat qiling.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.94f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 2. Illustrated Interactive Role Switcher Cards
            Text(
                text = "Kim sifatida kirmoqchisiz?",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AuthEntryMode.entries.forEach { mode ->
                    AuthRoleSelectorCard(
                        mode = mode,
                        selected = entryMode == mode,
                        onClick = {
                            if (!isLoading) {
                                entryMode = mode
                                errorMessage = null
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_mode_${mode.name}")
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3. Smooth Animated Code-Only Auth Card
            CleanCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = if (entryMode == AuthEntryMode.ADMIN_CENTER) PrimaryBlue else FrostCyanGlow
            ) {
                AnimatedContent(
                    targetState = entryMode,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 10 }) togetherWith
                            (fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { -it / 12 })
                    },
                    label = "auth_mode_card_transition"
                ) { mode ->
                    when (mode) {
                        AuthEntryMode.ADMIN_CENTER -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(60.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Default.AdminPanelSettings,
                                                contentDescription = "Administrator kirishi",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(32.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Administrator kirishi",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "Faqat maxsus Admin kodingiz bilan kiring. Kodni keyin kabinetdan o‘zgartira olasiz.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = !isNewCenterMode,
                                        onClick = {
                                            if (!isLoading) {
                                                isNewCenterMode = false
                                                errorMessage = null
                                            }
                                        },
                                        label = { Text("Kod bilan kirish") },
                                        modifier = Modifier.testTag("admin_mode_existing")
                                    )
                                    FilterChip(
                                        selected = isNewCenterMode,
                                        onClick = {
                                            if (!isLoading) {
                                                isNewCenterMode = true
                                                errorMessage = null
                                            }
                                        },
                                        label = { Text("Yangi markaz ochish") },
                                        modifier = Modifier.testTag("admin_mode_new_center")
                                    )
                                }

                                Spacer(Modifier.height(10.dp))

                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (isNewCenterMode) {
                                                "Markazingiz nomini va o‘zingiz xohlagan maxfiy Admin kodini kiriting. Keyin ustoz va ota-onalarga login-kod berasiz."
                                            } else {
                                                "O‘zingiz belgilagan Admin kirish kodini kiriting — markazingiz Neon bulut bazasidan darhol yuklanadi."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                if (isNewCenterMode) {
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedTextField(
                                        value = newCenterName,
                                        onValueChange = { newCenterName = it },
                                        label = { Text("O‘quv markazi nomi") },
                                        placeholder = { Text("Masalan: Ziyo Ta'lim Markazi") },
                                        leadingIcon = { Icon(Icons.Default.School, contentDescription = null) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_center_name_input")
                                    )
                                }

                                Spacer(Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = adminCode,
                                    onValueChange = { adminCode = it },
                                    label = {
                                        Text(if (isNewCenterMode) "Yangi Admin kirish kodi" else "Admin kirish kodi")
                                    },
                                    placeholder = { Text("Masalan: quvonchbek2011") },
                                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { adminCodeVisible = !adminCodeVisible }) {
                                            Icon(
                                                imageVector = if (adminCodeVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (adminCodeVisible) "Kodni yashirish" else "Kodni ko‘rsatish"
                                            )
                                        }
                                    },
                                    visualTransformation = if (adminCodeVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_code_input")
                                )

                                if (errorMessage != null) {
                                    Spacer(Modifier.height(14.dp))
                                    ErrorBanner(errorMessage!!)
                                }

                                Spacer(Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        if (isNewCenterMode && newCenterName.isBlank()) {
                                            errorMessage = "Iltimos, o‘quv markazi nomini kiriting."
                                            return@Button
                                        }
                                        if (adminCode.trim().length < 4) {
                                            errorMessage = "Admin kodi kamida 4 ta belgidan iborat bo‘lishi kerak."
                                            return@Button
                                        }
                                        errorMessage = null
                                        isLoading = true
                                        onParentAuthFlowStateChanged(true)

                                        scope.launch {
                                            onBeforeTeacherSignIn()
                                            val res = onVerifyAdminCode(
                                                adminCode,
                                                if (isNewCenterMode) newCenterName.trim() else null
                                            )
                                            res.onSuccess {
                                                isLoading = false
                                                onParentAuthFlowStateChanged(false)
                                                onAuthSuccess()
                                            }.onFailure { err ->
                                                isLoading = false
                                                onParentAuthFlowStateChanged(false)
                                                val rawMsg = err.localizedMessage.orEmpty()
                                                if (!isNewCenterMode && rawMsg.contains("Bunday Admin kodi topilmadi", ignoreCase = true)) {
                                                    isNewCenterMode = true
                                                    errorMessage = "Bu kodli markaz topilmadi. Agar birinchi marta ochayotgan bo‘lsangiz, markaz nomini yozib 'Markaz va kod yaratish' tugmasini bosing."
                                                } else {
                                                    errorMessage = rawMsg.ifBlank { "Admin kirish kodi noto‘g‘ri." }
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isLoading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PrimaryBlue,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("admin_code_sign_in_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = Color.White,
                                            strokeWidth = 2.5.dp
                                        )
                                    } else {
                                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (isNewCenterMode) "Markaz va kod yaratish" else "Admin panelini ochish",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }

                        AuthEntryMode.TEACHER_CODE -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_auth_teacher),
                                        contentDescription = "O'qituvchi paneli",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "O‘qituvchi paneliga kirish",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "Markaz administratori bergan login va kirish kodi bilan o‘z guruhlaringizni oching.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Administrator yaratgan login (masalan: ustoz.karim.482) va kirish kodini (masalan: UK-7394) kiriting — guruh va o‘quvchilaringiz darhol ochiladi.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Spacer(Modifier.height(14.dp))

                                OutlinedTextField(
                                    value = teacherLogin,
                                    onValueChange = { teacherLogin = it },
                                    label = { Text("O‘qituvchi logini") },
                                    placeholder = { Text("Masalan: ustoz.karim.482") },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("teacher_login_input")
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = teacherCode,
                                    onValueChange = { teacherCode = it },
                                    label = { Text("Kirish kodi") },
                                    placeholder = { Text("Masalan: UK-7394") },
                                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("teacher_code_input")
                                )

                                if (errorMessage != null) {
                                    Spacer(Modifier.height(14.dp))
                                    ErrorBanner(errorMessage!!)
                                }

                                Spacer(Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        if (teacherLogin.isBlank() || teacherCode.isBlank()) {
                                            errorMessage = "Iltimos, login va kirish kodini to‘liq kiriting."
                                            return@Button
                                        }
                                        errorMessage = null
                                        isLoading = true
                                        onParentAuthFlowStateChanged(true)

                                        scope.launch {
                                            onBeforeTeacherSignIn()
                                            val res = onVerifyTeacherInvite(teacherLogin, teacherCode)
                                            res.onSuccess {
                                                isLoading = false
                                                onParentAuthFlowStateChanged(false)
                                                onAuthSuccess()
                                            }.onFailure { err ->
                                                isLoading = false
                                                onParentAuthFlowStateChanged(false)
                                                errorMessage = err.localizedMessage
                                                    ?: "Login yoki kirish kodi noto‘g‘ri."
                                            }
                                        }
                                    },
                                    enabled = !isLoading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PrimaryBlue,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("teacher_code_sign_in_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = Color.White,
                                            strokeWidth = 2.5.dp
                                        )
                                    } else {
                                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "O‘qituvchi panelini ochish",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }

                        AuthEntryMode.PARENT_PORTAL -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(112.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_auth_parent),
                                        contentDescription = "Ota-ona va o'quvchi kabineti",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(
                                                        PrimaryBlueDark.copy(alpha = 0.86f),
                                                        PrimaryBlue.copy(alpha = 0.35f)
                                                    )
                                                )
                                            )
                                            .padding(14.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth(0.72f)) {
                                            Text(
                                                text = "Ota-ona va o‘quvchi kabineti",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "Farzandingizning baholari, davomati va to‘lovlarini uydan kuzating.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.92f)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Ustozingiz bergan login (masalan: azizbek.rahimov.482) va kirish kodini (masalan: AR-7394) yozing — barcha natijalar uydan turib ko‘rinadi.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Spacer(Modifier.height(14.dp))

                                OutlinedTextField(
                                    value = parentLogin,
                                    onValueChange = { parentLogin = it },
                                    label = { Text("Shaxsiy login") },
                                    placeholder = { Text("Masalan: azizbek.rahimov.482") },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("parent_login_input")
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = parentCode,
                                    onValueChange = { parentCode = it },
                                    label = { Text("Maxsus kirish kodi") },
                                    placeholder = { Text("Masalan: AR-7394") },
                                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("parent_code_input")
                                )

                                if (errorMessage != null) {
                                    Spacer(Modifier.height(14.dp))
                                    ErrorBanner(errorMessage!!)
                                }

                                Spacer(Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        if (parentLogin.isBlank() || parentCode.isBlank()) {
                                            errorMessage = "Iltimos, login va kirish kodini to‘liq kiriting."
                                            return@Button
                                        }
                                        errorMessage = null
                                        isLoading = true
                                        onParentAuthFlowStateChanged(true)

                                        scope.launch {
                                            val res = onVerifyParentPortal(parentLogin, parentCode)
                                            res.onSuccess {
                                                isLoading = false
                                                onParentAuthFlowStateChanged(false)
                                                onAuthSuccess()
                                            }.onFailure { err ->
                                                isLoading = false
                                                onParentAuthFlowStateChanged(false)
                                                errorMessage = err.localizedMessage
                                                    ?: "Login yoki kirish kodi noto‘g‘ri."
                                            }
                                        }
                                    },
                                    enabled = !isLoading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PrimaryBlue,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("parent_portal_sign_in_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = Color.White,
                                            strokeWidth = 2.5.dp
                                        )
                                    } else {
                                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Kabinetni ochish",
                                            style = MaterialTheme.typography.labelLarge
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

@Composable
private fun AuthRoleSelectorCard(
    mode: AuthEntryMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "role_card_scale"
    )

    val borderColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val accent = if (selected) MaterialTheme.colorScheme.primary else null

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .softNeumorphic(cornerRadius = 18.dp, pressed = pressed, accentGlow = accent)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
                else Color.Transparent
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = MaterialTheme.colorScheme.primary),
                onClick = onClick
            )
    ) {
        Surface(
            color = Color.Transparent,
            border = BorderStroke(if (selected) 1.8.dp else 0.dp, borderColor),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
            ) {
                Box {
                    Image(
                        painter = painterResource(id = mode.imageRes),
                        contentDescription = mode.titleUz,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Tanlangan",
                            tint = SuccessGreen,
                            modifier = Modifier
                                .size(16.dp)
                                .align(Alignment.BottomEnd)
                                .background(Color.White, CircleShape)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = mode.titleUz,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = mode.subtitleUz,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        color = ErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = ErrorRed,
            modifier = Modifier.padding(12.dp)
        )
    }
}
