package dev.flare.speedtest.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.NetworkType

fun NetworkType.icon(): ImageVector = when (this) {
    NetworkType.WIFI -> Icons.Rounded.Wifi
    NetworkType.CELLULAR -> Icons.Rounded.SignalCellularAlt
    NetworkType.ETHERNET -> Icons.Rounded.Lan
    NetworkType.VPN -> Icons.Rounded.VpnKey
    NetworkType.OTHER -> Icons.Rounded.Public
    NetworkType.OFFLINE -> Icons.Rounded.WifiOff
}

@Composable
fun NetworkType.label(): String = stringResource(
    when (this) {
        NetworkType.WIFI -> R.string.network_wifi
        NetworkType.CELLULAR -> R.string.network_cellular
        NetworkType.ETHERNET -> R.string.network_ethernet
        NetworkType.VPN -> R.string.network_vpn
        NetworkType.OTHER -> R.string.network_other
        NetworkType.OFFLINE -> R.string.network_offline
    },
)
