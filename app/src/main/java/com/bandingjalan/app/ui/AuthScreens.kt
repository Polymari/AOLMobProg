package com.bandingjalan.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bandingjalan.app.ui.theme.BrandMotion
import com.bandingjalan.app.ui.theme.E3CardSurface
import com.bandingjalan.app.ui.theme.E3Line
import com.bandingjalan.app.ui.theme.E3Olive
import com.bandingjalan.app.ui.theme.E3OliveText
import com.bandingjalan.app.ui.theme.E3Paper
import com.bandingjalan.app.ui.theme.E3PrimaryContainer
import com.bandingjalan.app.ui.theme.E3SecondaryBorder
import com.bandingjalan.app.ui.theme.E3SecondaryContainer
import com.bandingjalan.app.ui.theme.E3SurfaceContainer
import com.bandingjalan.app.ui.theme.E3Terracotta
import com.bandingjalan.app.ui.theme.E3TerracottaAccent
import com.bandingjalan.app.ui.theme.E3TerracottaText

/** Cold-start splash while the persisted session is being restored. */
@Composable
fun SplashScreen() {
    Surface(modifier = Modifier.fillMaxSize(), color = E3Paper) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BjMotif(size = 84.dp, filled = true)
                Spacer(Modifier.height(16.dp))
                Text("BandingJalan", style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Memuat jurnal perjalananmu…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private data class OnboardingPage(
    val eyebrow: String,
    val title: String,
    val body: String,
    val icon: ImageVector,
    val highlightPill: String,
    val previewTitle: String,
    val previewMeta: String,
    val stampText: String,
)

private val onboardingPages = listOf(
    OnboardingPage(
        eyebrow = "BANDINGKAN DENGAN JELAS",
        title = "Bandingkan destinasi",
        body = "Cari kota, lihat jarak tempuh, cuaca 4 hari, dan perkiraan biaya berdampingan sebelum memutuskan.",
        icon = Icons.AutoMirrored.Rounded.CompareArrows,
        highlightPill = "Jarak · Cuaca · Budget",
        previewTitle = "Bandung vs Bogor",
        previewMeta = "4 orang · budget Rp800.000",
        stampText = "PILIH",
    ),
    OnboardingPage(
        eyebrow = "ANGKA JUJUR MILIKMU",
        title = "Isi budget & tempat",
        body = "Tambahkan rincian biaya, bensin, dan tempat pilihanmu sendiri. Semua angka adalah taksiranmu — tidak pernah dibuat-buat.",
        icon = Icons.Rounded.AccountBalanceWallet,
        highlightPill = "Transparan · Realistis",
        previewTitle = "Farmhouse Lembang",
        previewMeta = "Tiket, bensin, makan · Hemat Rp120.000",
        stampText = "HEMAT",
    ),
    OnboardingPage(
        eyebrow = "SIAP DI PERJALANAN",
        title = "Simpan, buka offline",
        body = "Pilihan terbaik tersimpan rapi sebagai itinerary di perangkatmu dan tetap bisa dibuka kapan saja tanpa sinyal.",
        icon = Icons.Rounded.OfflinePin,
        highlightPill = "100% Bisa Offline",
        previewTitle = "Itinerary Kota Bandung",
        previewMeta = "Siap dibagikan ke grup perjalanan",
        stampText = "SIAP",
    ),
)

/** Onboarding (FA-FR-02): 3 pages, skippable to the auth gate only. */
@Composable
fun OnboardingScreen(onLogin: () -> Unit, onRegister: () -> Unit) {
    var index by remember { mutableStateOf(0) }
    val page = onboardingPages[index]
    val isLast = index == onboardingPages.lastIndex

    Surface(modifier = Modifier.fillMaxSize(), color = E3Paper) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BjMotif(size = 34.dp, filled = true)
                    Spacer(Modifier.width(8.dp))
                    Text("BandingJalan", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onLogin, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Lewati", color = E3Terracotta)
                }
            }

            Spacer(Modifier.weight(0.4f))

            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    fadeIn(tween(BrandMotion.NAV_DURATION_MS)) togetherWith fadeOut(tween(BrandMotion.NAV_DURATION_MS))
                },
                label = "onboarding",
            ) { item ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Travel Journal Postcard Preview
                    JournalCard(
                        highlighted = true,
                        contentPadding = PaddingValues(20.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(E3CardSurface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = E3Terracotta,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            CircularStamp(item.stampText, size = 62.dp)
                        }
                        Spacer(Modifier.height(16.dp))
                        MetricPill(
                            text = item.highlightPill,
                            containerColor = E3CardSurface,
                            contentColor = E3TerracottaText,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(item.previewTitle, style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            item.previewMeta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.height(28.dp))
                    Text(
                        "${item.eyebrow} · ${index + 1}/${onboardingPages.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = E3TerracottaAccent,
                        letterSpacing = 1.4.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(item.title, style = MaterialTheme.typography.displaySmall)
                    Spacer(Modifier.height(10.dp))
                    JournalRule()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        item.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.weight(0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    onboardingPages.indices.forEach { i ->
                        val selected = i == index
                        Box(
                            modifier = Modifier
                                .size(width = if (selected) 28.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(if (selected) E3Terracotta else E3Line),
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            if (isLast) {
                PrimaryButton("Masuk") { onLogin() }
                OutlinedButton(
                    onClick = onRegister,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, E3Line),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).heightIn(min = 52.dp),
                ) { Text("Buat akun baru", style = MaterialTheme.typography.labelLarge) }
            } else {
                PrimaryButton(
                    text = "Lanjut",
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                ) { index++ }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Login (FA-FR-03): email+password, one-tap demo account, Google placeholder. */
@Composable
fun LoginScreen(viewModel: AuthViewModel, onOpenRegister: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val state by viewModel.state.collectAsState()

    Surface(modifier = Modifier.fillMaxSize(), color = E3Paper) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            BjMotif(size = 56.dp, filled = true)
            Spacer(Modifier.height(16.dp))
            Text(
                "BANDINGJALAN",
                style = MaterialTheme.typography.labelSmall,
                color = E3TerracottaAccent,
                letterSpacing = 1.6.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text("Masuk", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
            JournalRule()
            Spacer(Modifier.height(8.dp))
            Text(
                "Jurnal akhir pekanmu tersimpan rapi dan tersinkron antar perangkat.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            if (!viewModel.isConfigured) {
                JournalCard {
                    Text(
                        "Backend belum dikonfigurasi — isi SUPABASE_URL & SUPABASE_PUBLISHABLE_KEY di local.properties.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            JournalCard(contentPadding = PaddingValues(18.dp)) {
                CredentialFields(
                    email = email,
                    onEmailChange = { email = it },
                    password = password,
                    onPasswordChange = { password = it },
                )
                ErrorMessage(state.message)
                Spacer(Modifier.height(6.dp))
                PrimaryButton("Masuk", enabled = !state.busy) { viewModel.login(email, password) }
                if (viewModel.hasDemoCredentials) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { viewModel.loginDemo() },
                        enabled = !state.busy,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, E3SecondaryBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = E3SecondaryContainer,
                            contentColor = E3OliveText,
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Masuk dengan akun demo", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "Google sign-in belum dikonfigurasi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = onOpenRegister,
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
            ) {
                Text("Belum punya akun? Buat akun", color = E3Terracotta)
            }
        }
    }
}

/** Register (FA-FR-03): email+password; confirm-email disabled for demo. */
@Composable
fun RegisterScreen(viewModel: AuthViewModel, onOpenLogin: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val state by viewModel.state.collectAsState()

    Surface(modifier = Modifier.fillMaxSize(), color = E3Paper) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            BjMotif(size = 56.dp, filled = true)
            Spacer(Modifier.height(16.dp))
            Text(
                "BANDINGJALAN",
                style = MaterialTheme.typography.labelSmall,
                color = E3TerracottaAccent,
                letterSpacing = 1.6.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text("Buat akun", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
            JournalRule()
            Spacer(Modifier.height(8.dp))
            Text(
                "Cukup email dan kata sandi. Versi demo langsung aktif tanpa konfirmasi email.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            if (!viewModel.isConfigured) {
                JournalCard {
                    Text(
                        "Backend belum dikonfigurasi — isi SUPABASE_URL & SUPABASE_PUBLISHABLE_KEY di local.properties.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            JournalCard(contentPadding = PaddingValues(18.dp)) {
                CredentialFields(
                    email = email,
                    onEmailChange = { email = it },
                    password = password,
                    onPasswordChange = { password = it },
                )
                ErrorMessage(state.message)
                Spacer(Modifier.height(6.dp))
                PrimaryButton("Daftar", enabled = !state.busy) { viewModel.register(email, password) }
            }

            Spacer(Modifier.height(16.dp))
            TextButton(
                onClick = onOpenLogin,
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
            ) {
                Text("Sudah punya akun? Masuk", color = E3Terracotta)
            }
        }
    }
}

@Composable
private fun CredentialFields(
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = E3Paper,
        unfocusedContainerColor = E3Paper,
        unfocusedBorderColor = E3Line,
        focusedBorderColor = E3Terracotta,
    )
    OutlinedTextField(
        value = email,
        onValueChange = onEmailChange,
        label = { Text("Email") },
        leadingIcon = {
            Icon(
                Icons.Rounded.Email,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = fieldColors,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
    )
    OutlinedTextField(
        value = password,
        onValueChange = onPasswordChange,
        label = { Text("Kata sandi (min. 6 karakter)") },
        leadingIcon = {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = fieldColors,
        visualTransformation = if (passwordVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(
                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (passwordVisible) "Sembunyikan sandi" else "Lihat sandi",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
    )
}
