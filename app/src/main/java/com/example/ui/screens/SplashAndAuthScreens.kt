package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CoachingCatalog
import com.example.data.GoogleSignInButton
import com.example.data.normalizeIndianPhone
import com.example.data.onGoogleSignInClicked
import com.example.data.startPhoneOtpVerification
import com.example.data.verifyPhoneOtpCode
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.GkcGold
import com.example.ui.theme.GkcGoldContainer
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcRoyalBlue
import com.example.ui.theme.GkcTealSuccess
import com.google.firebase.auth.PhoneAuthProvider

@Composable
fun GkcBrandLogoBadge(
    modifier: Modifier = Modifier,
    sizeDp: Int = 112
) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        border = BorderStroke(2.dp, GkcGold),
        shadowElevation = 6.dp,
        modifier = modifier.size(sizeDp.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.gkc_logo),
            contentDescription = CoachingCatalog.APP_BRAND,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        )
    }
}

@Composable
fun SplashLoadingScreen(strings: AppStrings) {
    var visible by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.85f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "splash_scale"
    )
    LaunchedEffect(Unit) { visible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(GkcNavy, GkcRoyalBlue, GkcNavy)
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(visible = visible, enter = fadeIn(tween(450))) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(32.dp)
            ) {
                GkcBrandLogoBadge(
                    sizeDp = 128,
                    modifier = Modifier.scale(scale)
                )
                Spacer(modifier = Modifier.height(22.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = GkcGold
                ) {
                    Text(
                        text = "ESTABLISHED EXCELLENCE • BEGUSARAI",
                        style = MaterialTheme.typography.labelSmall,
                        color = GkcNavy,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = strings.appBrand,
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.instituteName,
                    style = MaterialTheme.typography.titleMedium,
                    color = GkcGold,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(28.dp))
                CircularProgressIndicator(
                    color = GkcGold,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@Composable
fun AuthScreen(
    strings: AppStrings,
    language: String,
    selectedPortal: String,
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
    onPortalSelected: (String) -> Unit,
    onLanguageToggle: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    var activeOtpPortalScreen by rememberSaveable { mutableStateOf<String?>(null) }

    when (activeOtpPortalScreen) {
        "student" -> StudentLoginScreen(
            strings = strings,
            onBack = { activeOtpPortalScreen = null },
            onAuthSuccess = {
                onPortalSelected("student")
                onAuthSuccess()
            }
        )
        "teacher" -> TeacherLoginScreen(
            strings = strings,
            onBack = { activeOtpPortalScreen = null },
            onAuthSuccess = {
                onPortalSelected("teacher")
                onAuthSuccess()
            }
        )
        "admin" -> AdminLoginScreen(
            strings = strings,
            onBack = { activeOtpPortalScreen = null },
            onAuthSuccess = {
                onPortalSelected("admin")
                onAuthSuccess()
            }
        )
        else -> AuthPortalGatewayScreen(
            strings = strings,
            language = language,
            selectedPortal = selectedPortal,
            externalError = externalError,
            onClearExternalError = onClearExternalError,
            onLanguageToggle = onLanguageToggle,
            onPortalSelected = onPortalSelected,
            onAuthSuccess = onAuthSuccess,
            onOpenOtpPortal = { portal ->
                onClearExternalError()
                onPortalSelected(portal)
                activeOtpPortalScreen = portal
            }
        )
    }
}

@Composable
private fun AuthPortalGatewayScreen(
    strings: AppStrings,
    language: String,
    selectedPortal: String,
    externalError: String?,
    onClearExternalError: () -> Unit,
    onLanguageToggle: () -> Unit,
    onPortalSelected: (String) -> Unit,
    onAuthSuccess: () -> Unit,
    onOpenOtpPortal: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var signingInPortal by remember { mutableStateOf<String?>(null) }
    var localAuthError by remember { mutableStateOf<String?>(null) }
    var showOptionalOtpMenu by rememberSaveable { mutableStateOf(false) }

    val visibleError = externalError ?: localAuthError

    fun triggerGoogleSignIn(portal: String) {
        onClearExternalError()
        localAuthError = null
        onPortalSelected(portal)
        signingInPortal = portal
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                signingInPortal = null
                onAuthSuccess()
            },
            onAuthError = { msg ->
                signingInPortal = null
                localAuthError = msg
            },
            scope = scope,
            onAuthCancelled = {
                signingInPortal = null
            }
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFAFAFA)),
        color = Color(0xFFFAFAFA)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        onClick = onLanguageToggle,
                        modifier = Modifier
                            .testTag("auth_language_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = strings.languageLabel,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (language == "hi") "हिंदी / EN" else "EN / हिंदी",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        GkcBrandLogoBadge(sizeDp = 104)

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = CoachingCatalog.APP_BRAND,
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color(0xFF111827),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = CoachingCatalog.INSTITUTE_NAME,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF4B5563),
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp)

                        Spacer(modifier = Modifier.height(18.dp))

                        if (!visibleError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp)
                                    .testTag("auth_error_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = "Authentication error",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = visibleError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            localAuthError = null
                                            onClearExternalError()
                                        },
                                        modifier = Modifier.testTag("auth_error_dismiss")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Dismiss error",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PortalGoogleButtonCard(
                                title = "Student Login",
                                subtitle = "Google Account से प्रवेश",
                                icon = Icons.Outlined.School,
                                isLoading = signingInPortal == "student",
                                enabled = signingInPortal == null,
                                testTag = "portal_student_chip",
                                onClick = { triggerGoogleSignIn("student") }
                            )

                            PortalGoogleButtonCard(
                                title = "Teacher Login",
                                subtitle = "5 Authorized Accounts",
                                icon = Icons.Outlined.Groups,
                                isLoading = signingInPortal == "teacher",
                                enabled = signingInPortal == null,
                                testTag = "portal_teacher_chip",
                                onClick = { triggerGoogleSignIn("teacher") }
                            )

                            PortalGoogleButtonCard(
                                title = "Admin Login",
                                subtitle = "Only Approved Administrator",
                                icon = Icons.Outlined.VerifiedUser,
                                isLoading = signingInPortal == "admin",
                                enabled = signingInPortal == null,
                                testTag = "portal_admin_chip",
                                onClick = { triggerGoogleSignIn("admin") }
                            )
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp)

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = strings.developedByFooter,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF4B5563),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                TextButton(
                    onClick = { showOptionalOtpMenu = !showOptionalOtpMenu },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("gateway_optional_otp_toggle")
                ) {
                    Icon(
                        Icons.Filled.Sms,
                        contentDescription = null,
                        tint = Color(0xFF6B7280),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Optional: Phone OTP Login",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF6B7280)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showOptionalOtpMenu) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = Color(0xFF6B7280),
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(visible = showOptionalOtpMenu) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenOtpPortal("student") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) { Text("Student OTP") }
                        OutlinedButton(
                            onClick = { onOpenOtpPortal("teacher") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) { Text("Teacher OTP") }
                        OutlinedButton(
                            onClick = { onOpenOtpPortal("admin") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) { Text("Admin OTP") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalGoogleButtonCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isLoading: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFF3F4F6),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    color = GkcNavy,
                    strokeWidth = 2.5.dp
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color(0xFF111827),
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF111827),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF4B5563),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun StudentLoginScreen(
    strings: AppStrings,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    BackHandler { onBack() }
    PortalOtpAndGoogleScreen(
        portalTitle = "Student Login & Registration",
        portalBadge = "FREE GOOGLE SIGN-IN • UNLIMITED STUDENTS",
        portalDescription = "Sign in free with Google (Spark Plan ready) to register for Classes 1–12 (CBSE / BSEB), access study materials, homework, online tests, and GKC AI TEACHER. Phone OTP is also available as an optional sign-in method.",
        portalIcon = Icons.Filled.School,
        defaultPhoneHint = "10-digit student mobile (e.g. 9876543210)",
        strings = strings,
        onBack = onBack,
        onAuthSuccess = onAuthSuccess
    )
}

@Composable
fun TeacherLoginScreen(
    strings: AppStrings,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    BackHandler { onBack() }
    PortalOtpAndGoogleScreen(
        portalTitle = "Authorized Teacher Login",
        portalBadge = "5-TEACHER BACKEND WHITELIST",
        portalDescription = "Sign in with your Admin-authorized Google Email (or optional Phone OTP). Strictly limited to active faculty slots (Slot 1 & Slot 2 active; Slot 3 pending confirmation; Slots 4 & 5 reserved).",
        portalIcon = Icons.Filled.VerifiedUser,
        defaultPhoneHint = "Authorized teacher mobile (+91...)",
        strings = strings,
        onBack = onBack,
        onAuthSuccess = onAuthSuccess
    )
}

@Composable
fun AdminLoginScreen(
    strings: AppStrings,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    BackHandler { onBack() }
    PortalOtpAndGoogleScreen(
        portalTitle = "Administrator Login",
        portalBadge = "SEPARATE ADMIN ROLE",
        portalDescription = "Sign in with the verified Administrator Google account (or optional +919905323709 Phone OTP). Full institute management plus separate Teacher 1 role enforcement.",
        portalIcon = Icons.Filled.AdminPanelSettings,
        defaultPhoneHint = "Admin mobile (+919905323709)",
        strings = strings,
        onBack = onBack,
        onAuthSuccess = onAuthSuccess
    )
}

@Composable
private fun PortalOtpAndGoogleScreen(
    portalTitle: String,
    portalBadge: String,
    portalDescription: String,
    portalIcon: ImageVector,
    defaultPhoneHint: String,
    strings: AppStrings,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phoneInput by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var isSendingOtp by remember { mutableStateOf(false) }
    var isVerifyingOtp by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showPhoneOtpSection by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(colors = listOf(GkcNavy, GkcRoyalBlue, MaterialTheme.colorScheme.background))
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("portal_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(4.dp))
                Text(strings.appBrand, style = MaterialTheme.typography.titleMedium, color = GkcGold)
            }

            Spacer(Modifier.height(8.dp))
            GkcBrandLogoBadge(sizeDp = 78)
            Spacer(Modifier.height(14.dp))

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = GkcGoldContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(portalIcon, contentDescription = null, tint = GkcNavy, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = portalBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = GkcNavy,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(portalTitle, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        portalDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (statusMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Text(
                        "Primary Free Sign-In (Spark Plan)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    GoogleSignInButton(
                        label = strings.signInWithGoogle,
                        onAuthSuccess = {
                            errorMessage = null
                            onAuthSuccess()
                        },
                        onAuthError = { msg -> errorMessage = msg }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            "  OPTIONAL  ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    OutlinedButton(
                        onClick = { showPhoneOtpSection = !showPhoneOtpSection },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_optional_phone_otp")
                    ) {
                        Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (showPhoneOtpSection) "Hide Optional Phone OTP"
                            else "Optional: Sign in with Phone OTP"
                        )
                    }

                    AnimatedVisibility(visible = showPhoneOtpSection) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Phone OTP (requires Firebase Phone Auth enabled in Firebase Console)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { phoneInput = it },
                                label = { Text(defaultPhoneHint) },
                                prefix = { Text("+91 ") },
                                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("phone_otp_input")
                            )

                            if (verificationId == null) {
                                Button(
                                    onClick = {
                                        errorMessage = null
                                        statusMessage = null
                                        isSendingOtp = true
                                        startPhoneOtpVerification(
                                            context = context,
                                            rawPhoneNumber = phoneInput,
                                            resendToken = resendToken,
                                            onCodeSent = { verId, token ->
                                                isSendingOtp = false
                                                verificationId = verId
                                                resendToken = token
                                                statusMessage = "OTP sent to ${normalizeIndianPhone(phoneInput)}"
                                            },
                                            onInstantVerified = {
                                                isSendingOtp = false
                                                onAuthSuccess()
                                            },
                                            onVerificationFailed = { msg ->
                                                isSendingOtp = false
                                                errorMessage = msg
                                            }
                                        )
                                    },
                                    enabled = !isSendingOtp && phoneInput.filter(Char::isDigit).length >= 10,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("send_otp_button")
                                ) {
                                    if (isSendingOtp) {
                                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White)
                                    } else {
                                        Icon(Icons.Filled.Sms, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Send Firebase OTP")
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                                    label = { Text("Enter 6-Digit OTP") },
                                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("otp_code_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            errorMessage = null
                                            isVerifyingOtp = true
                                            verifyPhoneOtpCode(
                                                verificationId = verificationId.orEmpty(),
                                                otpCode = otpCode,
                                                scope = scope,
                                                onSuccess = {
                                                    isVerifyingOtp = false
                                                    onAuthSuccess()
                                                },
                                                onError = { msg ->
                                                    isVerifyingOtp = false
                                                    errorMessage = msg
                                                }
                                            )
                                        },
                                        enabled = !isVerifyingOtp && otpCode.length == 6,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("verify_otp_button")
                                    ) {
                                        if (isVerifyingOtp) {
                                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White)
                                        } else {
                                            Text("Verify OTP")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            verificationId = null
                                            otpCode = ""
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Change") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingRoleSetupScreen(
    strings: AppStrings,
    userId: String,
    userEmail: String,
    userPhone: String,
    defaultName: String,
    photoUrl: String,
    isBusy: Boolean,
    actionError: String?,
    onRegisterStudent: (name: String, phone: String, className: String, board: String, section: String, parentPhone: String) -> Unit,
    onSkipForNow: () -> Unit,
    onLogout: () -> Unit
) {
    var fullName by remember(defaultName) { mutableStateOf(defaultName) }
    var mobileNumber by remember(userPhone) { mutableStateOf(userPhone) }
    var parentContact by remember { mutableStateOf("") }
    var selectedClass by remember { mutableStateOf("Class 10") }
    var selectedBoard by remember { mutableStateOf("CBSE") }
    var selectedSection by remember { mutableStateOf("A") }
    var classDropdownExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 540.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (photoUrl.isNotBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "Google profile picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.AccountCircle,
                                    contentDescription = "Student avatar",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = strings.appBrand,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (userEmail.isNotBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "UID: ${userId.take(10)}...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onLogout,
                    modifier = Modifier.testTag("onboarding_logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = strings.logout)
                    Spacer(Modifier.width(4.dp))
                    Text(strings.logout)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!actionError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Text(
                        text = actionError,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = GkcGoldContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "STUDENT PROFILE CREATED • COMPLETE YOUR ACADEMIC DETAILS",
                            style = MaterialTheme.typography.labelSmall,
                            color = GkcNavy,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    Text(
                        text = strings.completeStudentProfile,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Your Google account is registered as a Student. Add your class, board, and section below (mobile and parent contact are optional initially).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Student Full Name") },
                        leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_name_input")
                    )

                    OutlinedTextField(
                        value = mobileNumber,
                        onValueChange = { mobileNumber = it },
                        label = { Text("1. Mobile Number (Optional)") },
                        placeholder = { Text("e.g. 9876543210") },
                        leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        enabled = userPhone.isBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_mobile_input")
                    )

                    ExposedDropdownMenuBox(
                        expanded = classDropdownExpanded,
                        onExpandedChange = { classDropdownExpanded = !classDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedClass,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("2. ${strings.selectClass} (1–12)") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = classDropdownExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                                .testTag("student_class_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = classDropdownExpanded,
                            onDismissRequest = { classDropdownExpanded = false }
                        ) {
                            CoachingCatalog.classesList.forEach { cls ->
                                DropdownMenuItem(
                                    text = { Text(cls) },
                                    onClick = {
                                        selectedClass = cls
                                        classDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Text("3. ${strings.selectBoard}", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CoachingCatalog.boardsList.forEach { board ->
                            FilterChip(
                                selected = selectedBoard == board,
                                onClick = { selectedBoard = board },
                                label = { Text(board) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    Text("4. ${strings.section}", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CoachingCatalog.sectionsList.forEach { sec ->
                            FilterChip(
                                selected = selectedSection == sec,
                                onClick = { selectedSection = sec },
                                label = { Text("Sec $sec") },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = parentContact,
                        onValueChange = { parentContact = it },
                        label = { Text("5. Parent / Guardian Contact (Optional)") },
                        placeholder = { Text("Optional parent mobile") },
                        leadingIcon = { Icon(Icons.Filled.FamilyRestroom, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_parent_contact_input")
                    )

                    Button(
                        onClick = {
                            onRegisterStudent(
                                fullName,
                                mobileNumber,
                                selectedClass,
                                selectedBoard,
                                selectedSection,
                                parentContact
                            )
                        },
                        enabled = !isBusy && fullName.trim().length >= 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("student_register_submit"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White)
                        } else {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.saveAndContinue)
                        }
                    }

                    OutlinedButton(
                        onClick = onSkipForNow,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("student_skip_setup_button")
                    ) {
                        Text("Skip for Now & Open Student Dashboard")
                    }
                }
            }
        }
    }
}

@Composable
fun AccountDisabledScreen(
    fullName: String,
    email: String,
    onLogout: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Account disabled",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Account Deactivated",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = buildString {
                            if (fullName.isNotBlank()) append("$fullName, ")
                            append("your GKC PARIWAR account")
                            if (email.isNotBlank()) append(" ($email)")
                            append(" has been deactivated by the administrator. Protected dashboards, study materials, submissions, and GKC AI TEACHER are blocked.")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Please contact GYAN KUNJ CLASSES administration if you believe this is a mistake.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = onLogout,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("account_disabled_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

