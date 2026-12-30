package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.JarvisViewModel
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.AmberTactical
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.HudBorderAmber
import com.example.ui.theme.HudBorderSubtle
import com.example.ui.theme.MistSecondary
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightText

// Owner's UPI ID receives ₹200 directly when users tap Pay ₹200 via UPI.
private const val OWNER_UPI_ID = "7905226898@fam"

private data class ProBenefit(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

private val ProBenefits = listOf(
    ProBenefit("Priority Neural Speed", "Faster responses on complex questions and protocols", Icons.Rounded.Speed),
    ProBenefit("All 6 Friendly Voices", "Jarvis, Friday, Ultron, Vision, Edith & Atlas unlocked", Icons.Rounded.GraphicEq),
    ProBenefit("Vision & Photo Intelligence", "Deep photo analysis and instant visual Q&A", Icons.Rounded.ImageSearch),
    ProBenefit("Cloud Profile Sync", "Keep voice settings synced across your Android devices", Icons.Rounded.CloudSync),
    ProBenefit("Executive Log Summaries", "One-tap smart briefings across all saved notes", Icons.Rounded.AutoAwesome)
)

@Composable
fun PremiumScreen(
    viewModel: JarvisViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var paymentNotice by remember { mutableStateOf<String?>(null) }

    fun launchOwnerUpiPayment() {
        val upiId = OWNER_UPI_ID.trim()
        val upiUri = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", upiId)
            .appendQueryParameter("pn", "Jarvis AI")
            .appendQueryParameter("am", "200.00")
            .appendQueryParameter("cu", "INR")
            .appendQueryParameter("tn", "Jarvis Pro Monthly")
            .build()
        val intent = Intent(Intent.ACTION_VIEW, upiUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (!launched) {
            paymentNotice = "No UPI app (FamPay, PhonePe, GPay, or Paytm) was found on this device. Install a UPI app to send ₹200 to $upiId."
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassHudCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = HudBorderAmber,
                    backgroundColor = ObsidianVoid.copy(alpha = 0.85f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        AmberTactical.copy(alpha = 0.22f),
                                        ObsidianVoid.copy(alpha = 0.90f)
                                    )
                                )
                            )
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(AmberTactical.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = stringResource(R.string.premium_title),
                                tint = AmberTactical,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.premium_title),
                            style = MaterialTheme.typography.displayLarge,
                            color = StarlightText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.premium_price),
                                style = MaterialTheme.typography.displayLarge,
                                color = AmberTactical
                            )
                            Text(
                                text = stringResource(R.string.premium_per_month),
                                style = MaterialTheme.typography.titleMedium,
                                color = MistSecondary,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = { launchOwnerUpiPayment() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberTactical,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("subscribe_premium_button")
                        ) {
                            Text(
                                text = "Pay ₹200 via UPI",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onClose,
                            border = BorderStroke(1.dp, HudBorderSubtle),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("back_from_premium_button")
                        ) {
                            Text("Back to Home", color = StarlightText)
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Opens your own UPI app (FamPay, PhonePe, GPay, or Paytm) to pay ₹200 directly to the creator.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            item {
                Text(
                    text = "INCLUDED IN PRO",
                    style = MaterialTheme.typography.titleSmall,
                    color = ArcCyan,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item {
                GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        ProBenefits.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = AmberTactical,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = StarlightText
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MistSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldOnline,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (index < ProBenefits.lastIndex) {
                                HorizontalDivider(color = HudBorderSubtle)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    paymentNotice?.let { notice ->
        AlertDialog(
            onDismissRequest = { paymentNotice = null },
            containerColor = GlassElevated,
            title = { Text("UPI Payment", color = StarlightText) },
            text = { Text(notice, style = MaterialTheme.typography.bodyMedium, color = MistSecondary) },
            confirmButton = {
                TextButton(onClick = { paymentNotice = null }) {
                    Text("OK", color = AmberTactical)
                }
            }
        )
    }
}
