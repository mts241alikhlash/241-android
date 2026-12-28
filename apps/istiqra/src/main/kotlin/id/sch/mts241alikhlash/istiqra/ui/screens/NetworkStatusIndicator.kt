package id.sch.mts241alikhlash.istiqra.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.mts241alikhlash.istiqra.R
import id.sch.mts241alikhlash.istiqra.ui.components.ActionButton
import id.sch.mts241alikhlash.istiqra.ui.components.ActionStyle
import id.sch.mts241alikhlash.istiqra.ui.components.AppDialog
import id.sch.mts241alikhlash.istiqra.ui.components.NetworkStatus
import id.sch.mts241alikhlash.istiqra.ui.theme.DMSansFontFamily
import id.sch.mts241alikhlash.istiqra.ui.theme.TextPrimary
import id.sch.mts241alikhlash.istiqra.ui.theme.WebTokens

data class NetworkIndicator(
    @DrawableRes val icon: Int,
    val description: String,
    val warning: Boolean,
)

fun networkIndicatorOf(
    status: NetworkStatus,
    serverUnreachable: Boolean,
): NetworkIndicator =
    when {
        status == NetworkStatus.OFFLINE -> NetworkIndicator(R.drawable.ic_network_offline, "Tidak ada internet", warning = true)
        serverUnreachable -> NetworkIndicator(R.drawable.ic_network_server_problem, "Server tidak terjangkau", warning = true)
        status == NetworkStatus.WIFI -> NetworkIndicator(R.drawable.ic_network_wifi, "Terhubung Wi-Fi", warning = false)
        status == NetworkStatus.CELLULAR -> NetworkIndicator(R.drawable.ic_network_cellular, "Terhubung data seluler", warning = false)
        else -> NetworkIndicator(R.drawable.ic_network_other, "Terhubung internet", warning = false)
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
    Icon(
        painter = painterResource(indicator.icon),
        contentDescription = indicator.description,
        tint = color,
        modifier =
            Modifier
                .background(color.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .size(18.dp),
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
