package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.CyberPurpleContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenContainer
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.SpartanBlack
import com.example.ui.theme.SpartanBorder
import com.example.ui.theme.SpartanSurface
import com.example.ui.theme.SpartanSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ActivationScreen(
    errorMessage: String?,
    unlockAnimating: Boolean,
    onSubmitKey: (String) -> Unit,
    onClearError: () -> Unit,
) {
    var keyInput by rememberSaveable { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current
    val shakeOffset = remember { Animatable(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "activation_pulse")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_alpha",
    )

    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            for (delta in listOf(-14f, 14f, -10f, 10f, -5f, 0f)) {
                shakeOffset.animateTo(delta, animationSpec = tween(45))
            }
        }
    }

    Scaffold(
        containerColor = SpartanBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Hero Cybernetic Background
            Image(
                painter = painterResource(id = R.drawable.img_spartan_hero_1797328555492),
                contentDescription = "Fondo futurista Spartan",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .alpha(0.55f),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                SpartanBlack.copy(alpha = 0.25f),
                                SpartanBlack.copy(alpha = 0.78f),
                                SpartanBlack,
                            )
                        )
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Spacer(Modifier.height(16.dp))

                // Emblem Badge
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .border(
                            width = 2.5.dp,
                            brush = Brush.sweepGradient(
                                listOf(
                                    NeonGreen.copy(alpha = glowAlpha),
                                    CyberPurple,
                                    NeonGreen.copy(alpha = glowAlpha),
                                )
                            ),
                            shape = CircleShape,
                        )
                        .background(SpartanBlack),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_spartan_emblem_1797328555027),
                        contentDescription = "Emblema HACK SPARTAN XMX",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape),
                    )
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    text = "HACK SPARTAN XMX",
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    letterSpacing = 1.6.sp,
                )

                Spacer(Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CyberPurpleContainer)
                        .border(1.dp, CyberPurple.copy(alpha = 0.7f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "FAKE LAG PRO • MOTOR VPN LOCAL",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = CyberPurple,
                        letterSpacing = 0.8.sp,
                    )
                }

                Spacer(Modifier.height(28.dp))

                // Activation Card
                Surface(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .graphicsLayer { translationX = shakeOffset.value }
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    if (errorMessage != null) AlertRed else NeonGreen.copy(alpha = 0.65f),
                                    CyberPurple.copy(alpha = 0.75f),
                                )
                            ),
                            shape = RoundedCornerShape(22.dp),
                        ),
                    shape = RoundedCornerShape(22.dp),
                    color = SpartanSurface,
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NeonGreenContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = NeonGreen,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "SISTEMA DE LICENCIA",
                                    fontFamily = OrbitronFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "Introduce tu KEY para desbloquear la burbuja y el motor.",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = {
                                keyInput = it
                                if (errorMessage != null) onClearError()
                            },
                            singleLine = true,
                            label = {
                                Text(
                                    text = "KEY DE ACTIVACIÓN",
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 11.sp,
                                )
                            },
                            placeholder = {
                                Text(
                                    text = "Ej. SPARTAN10K",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = TextSecondary.copy(alpha = 0.5f),
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = "Icono llave",
                                    tint = NeonGreen,
                                )
                            },
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = TextPrimary,
                                letterSpacing = 1.5.sp,
                            ),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    keyboardController?.hide()
                                    onSubmitKey(keyInput)
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonGreen,
                                unfocusedBorderColor = SpartanBorder,
                                errorBorderColor = AlertRed,
                                focusedLabelColor = NeonGreen,
                                unfocusedLabelColor = TextSecondary,
                                cursorColor = NeonGreen,
                                focusedContainerColor = SpartanSurfaceVariant,
                                unfocusedContainerColor = SpartanSurfaceVariant,
                            ),
                            isError = errorMessage != null,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("license_key_input"),
                        )

                        AnimatedVisibility(visible = errorMessage != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AlertRedContainer)
                                    .border(1.dp, AlertRed, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = AlertRed,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = errorMessage ?: "KEY INVÁLIDA",
                                    fontFamily = OrbitronFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = AlertRed,
                                )
                            }
                        }

                        Button(
                            onClick = {
                                keyboardController?.hide()
                                onSubmitKey(keyInput)
                            },
                            enabled = !unlockAnimating,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("activate_key_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonGreen,
                                contentColor = SpartanBlack,
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "ACTIVAR",
                                fontFamily = OrbitronFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                letterSpacing = 1.4.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Simulación local controlada mediante VpnService con tu consentimiento explícito.",
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 11.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 360.dp),
                )
            }

            // Unlock Success Cyber Animation Overlay
            AnimatedVisibility(
                visible = unlockAnimating,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SpartanBlack.copy(alpha = 0.94f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(110.dp)
                                .clip(CircleShape)
                                .background(NeonGreenContainer)
                                .border(3.dp, NeonGreen, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Desbloqueado",
                                tint = NeonGreen,
                                modifier = Modifier.size(58.dp),
                            )
                        }
                        Text(
                            text = "KEY VERIFICADA",
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = NeonGreen,
                            letterSpacing = 2.sp,
                        )
                        Text(
                            text = "DESBLOQUEANDO HACK SPARTAN XMX...",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = TextPrimary,
                        )
                    }
                }
            }
        }
    }
}
