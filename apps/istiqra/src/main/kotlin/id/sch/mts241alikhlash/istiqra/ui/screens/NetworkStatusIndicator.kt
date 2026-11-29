package id.sch.mts241alikhlash.istiqra.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.mts241alikhlash.istiqra.ui.components.ActionButton
import id.sch.mts241alikhlash.istiqra.ui.components.ActionStyle
import id.sch.mts241alikhlash.istiqra.ui.components.AppDialog
import id.sch.mts241alikhlash.istiqra.ui.components.NetworkStatus
import id.sch.mts241alikhlash.istiqra.ui.theme.DMSansFontFamily
import id.sch.mts241alikhlash.istiqra.ui.theme.TextPrimary
import id.sch.mts241alikhlash.istiqra.ui.theme.WebTokens

data class NetworkIndicator(
    val label: String,
    val description: String,
    val warning: Boolean,
)

fun networkIndicatorOf(
    status: NetworkStatus,
    serverUnreachable: Boolean,
): NetworkIndicator =
    when {
        status == NetworkStatus.OFFLINE -> NetworkIndicator("Offline", "Tidak ada internet", warning = true)
        serverUnreachable -> NetworkIndicator("Server", "Server tidak terjangkau", warning = true)
        status == NetworkStatus.WIFI -> NetworkIndicator("Wi-Fi", "Terhubung Wi-Fi", warning = false)
        status == NetworkStatus.CELLULAR -> NetworkIndicator("Seluler", "Terhubung data seluler", warning = false)
        else -> NetworkIndicator("Internet", "Terhubung internet", warning = false)
    }

fun networkMessageOf(
    status: NetworkStatus,
    serverUnreachable: Boolean,
): String =
    when {
        status == NetworkStatus.OFFLINE ->
            "Tidak ada koneksi internet. Jawaban disimpan di HP dan dikirim saat online kembali."
        serverUnreachable ->
            "Jaringan aktif, tetapi server tidak bisa dihubungi. Jawaban tetap disimpan di HP dan dikirim saat server bisa dihubungi."
        status == NetworkStatus.WIFI -> "Terhubung lewat Wi-Fi."
        status == NetworkStatus.CELLULAR -> "Terhubung lewat data seluler."
        else -> "Terhubung ke internet."
    }

@Composable
fun NetworkStatusChip(
    status: NetworkStatus,
    serverUnreachable: Boolean,
    onClick: () -> Unit,
) {
    val indicator = networkIndicatorOf(status, serverUnreachable)
    val color = if (indicator.warning) WebTokens.Destructive else WebTokens.MutedForeground
    Text(
        text = indicator.label,
        modifier =
            Modifier
                .semantics { contentDescription = indicator.description }
                .clickable(onClick = onClick)
                .background(color.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        fontFamily = DMSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        color = color,
    )
}

@Composable
fun NetworkStatusDialog(
    status: NetworkStatus,
    serverUnreachable: Boolean,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    AppDialog(
        title = "Status jaringan",
        onDismiss = onDismiss,
        footerEnd =
            if (status == NetworkStatus.OFFLINE) {
                {
                    ActionButton(
                        text = "Atur internet",
                        style = ActionStyle.Outline,
                        onClick = onOpenSettings,
                    )
                }
            } else {
                null
            },
    ) {
        Text(
            text = networkMessageOf(status, serverUnreachable),
            fontFamily = DMSansFontFamily,
            fontSize = 13.sp,
            color = TextPrimary,
        )
    }
}
