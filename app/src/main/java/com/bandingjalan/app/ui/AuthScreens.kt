package com.bandingjalan.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bandingjalan.app.ui.theme.BrandMotion

/** Cold-start splash while the persisted session is being restored (no login flash, §6.1). */
@Composable
fun SplashScreen() {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("BandingJalan", style = MaterialTheme.typography.displayMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "…memuat jurnalmu",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private data class OnboardingPage(val title: String, val body: String)

private val onboardingPages = listOf(
    OnboardingPage(
        "Bandingkan destinasi",
        "Cari kota, lihat jarak, cuaca, dan perkiraan biaya berdampingan sebelum memutuskan.",
    ),
    OnboardingPage(
        "Isi budget & tempat",
        "Tambah rincian biaya dan tempat pilihanmu sendiri. Semua angka adalah taksiranmu — tidak pernah dibuat-buat.",
    ),
    OnboardingPage(
        "Simpan, buka offline",
        "Pilihanmu tersimpan di perangkat dan tetap bisa dibuka tanpa internet.",
    ),
)

/** Onboarding (FA-FR-02): 3 pages, skippable to the gate only — never into the app (§6.1). */
@Composable
fun OnboardingScreen(onLogin: () -> Unit, onRegister: () -> Unit) {
    var index by remember { mutableStateOf(0) }
    val page = onboardingPages[index]
    val isLast = index == onboardingPages.lastIndex

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
            TextButton(onClick = onLogin, modifier = Modifier.heightIn(min = 48.dp)) { Text("Lewati") }
        }
        Spacer(Modifier.weight(0.5f))
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                fadeIn(tween(BrandMotion.NAV_DURATION_MS)) togetherWith fadeOut(tween(BrandMotion.NAV_DURATION_MS))
            },
            label = "onboarding",
        ) {
            Column {
                // Round 7 (Stitch prototypes): step eyebrow + hand-drawn rule
                // frame the hero; filled BJ motif replaces the old drawn Box.
                Text(
                    "Langkah ${index + 1} dari ${onboardingPages.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.5.sp,
                )
                Spacer(Modifier.height(12.dp))
                BjMotif(size = 96.dp, filled = true)
                Spacer(Modifier.height(16.dp))
                Text(it.title, style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(8.dp))
                JournalRule()
                Spacer(Modifier.height(8.dp))
                Text(it.body, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Spacer(Modifier.weight(0.5f))
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            onboardingPages.indices.forEach { i ->
                val selected = i == index
                Box(
                    modifier = Modifier
                        .size(width = if (selected) 24.dp else 8.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                        ),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        if (isLast) {
            PrimaryButton("Masuk") { onLogin() }
            OutlinedButton(
                onClick = onRegister,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).heightIn(min = 48.dp),
            ) { Text("Buat akun") }
        } else {
            PrimaryButton("Lanjut") { index++ }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Login (FA-FR-03): email+password, one-tap demo account, Google placeholder (FA-3). */
@Composable
fun LoginScreen(viewModel: AuthViewModel, onOpenRegister: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Text(
            "BANDINGJALAN",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.5.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text("Masuk", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        JournalRule()
        Spacer(Modifier.height(8.dp))
        Text(
            "Jurnal weekend-mu tersimpan dan tersinkron antar perangkat.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(24.dp))
        if (!viewModel.isConfigured) {
            Text(
                "Backend belum dikonfigurasi — isi SUPABASE_URL & SUPABASE_PUBLISHABLE_KEY di local.properties.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
        CredentialFields(
            email = email,
            onEmailChange = { email = it },
            password = password,
            onPasswordChange = { password = it },
        )
        ErrorMessage(state.message)
        PrimaryButton("Masuk", enabled = !state.busy) { viewModel.login(email, password) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { viewModel.loginDemo() },
            enabled = !state.busy,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Masuk dengan akun demo") }
        Spacer(Modifier.height(8.dp))
        // Round 3: honest status caption, not a dead disabled button pill.
        Text(
            "Google sign-in belum dikonfigurasi.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onOpenRegister, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
            Text("Belum punya akun? Buat akun")
        }
    }
}

/** Register (FA-FR-03): email+password; confirm-email disabled for demo (D-FA3). */
@Composable
fun RegisterScreen(viewModel: AuthViewModel, onOpenLogin: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Text(
            "BANDINGJALAN",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.5.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text("Buat akun", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        JournalRule()
        Spacer(Modifier.height(8.dp))
        Text(
            "Email dan kata sandi saja. Versi demo: tanpa konfirmasi email (D-FA3).",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(24.dp))
        if (!viewModel.isConfigured) {
            Text(
                "Backend belum dikonfigurasi — isi SUPABASE_URL & SUPABASE_PUBLISHABLE_KEY di local.properties.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
        CredentialFields(
            email = email,
            onEmailChange = { email = it },
            password = password,
            onPasswordChange = { password = it },
        )
        ErrorMessage(state.message)
        PrimaryButton("Daftar", enabled = !state.busy) { viewModel.register(email, password) }
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onOpenLogin, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
            Text("Sudah punya akun? Masuk")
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
    // Round 7: password visibility toggle (≥48dp text target, no icon pack).
    var passwordVisible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = email,
        onValueChange = onEmailChange,
        label = { Text("Email") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    )
    OutlinedTextField(
        value = password,
        onValueChange = onPasswordChange,
        label = { Text("Kata sandi (minimal 6 karakter)") },
        singleLine = true,
        visualTransformation = if (passwordVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        trailingIcon = {
            TextButton(
                onClick = { passwordVisible = !passwordVisible },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (passwordVisible) "Sembunyikan" else "Lihat")
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    )
}
