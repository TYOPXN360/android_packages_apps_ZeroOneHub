/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.hub.screens

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.zeroone.hub.R
import org.zeroone.hub.data.readSysInt
import org.zeroone.hub.data.readSysJson
import org.zeroone.hub.data.writeSysInt
import org.zeroone.hub.data.writeSysString
import org.zeroone.hub.ui.HubChoiceRow
import org.zeroone.hub.ui.HubGroup
import org.zeroone.hub.ui.HubPage
import org.zeroone.hub.ui.HubToggleRow

private const val KEY_DNS = "zeroone_dns_config"
private const val KEY_IDLE_RADIO = "zeroone_idle_radio_config"
private const val KEY_NFC_OFF = "zeroone_nfc_auto_off_min"

/** What a private DNS setting is called; a host set some other way is shown as it is. */
@Composable
internal fun dnsName(host: String): String = when (host) {
    "" -> stringResource(R.string.sec2_dns_keep)
    "off" -> stringResource(R.string.sec2_dns_off)
    "auto" -> stringResource(R.string.sec2_dns_auto)
    "dns.adguard-dns.com" -> "AdGuard"
    "1dot1dot1dot1.cloudflare-dns.com" -> "Cloudflare"
    "dns.quad9.net" -> "Quad9"
    else -> host
}

private val DNS_HOSTS = listOf(
    "", "off", "auto", "dns.adguard-dns.com", "1dot1dot1dot1.cloudflare-dns.com", "dns.quad9.net",
)

/** The hosts for Wi-Fi and for mobile data, as [dnsName] takes them. */
internal fun privateDnsHosts(context: Context): Pair<String, String> =
    readSysJson(context, KEY_DNS).let { it.optString("wifiHost", "") to it.optString("mobileHost", "") }

/** Private DNS, one setting for Wi-Fi and one for mobile data. */
@Composable
fun PrivateDnsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val dns = remember { readSysJson(context, KEY_DNS) }
    var wifi by remember { mutableStateOf(dns.optString("wifiHost", "")) }
    var mobile by remember { mutableStateOf(dns.optString("mobileHost", "")) }
    var captive by remember { mutableStateOf(dns.optBoolean("autoBypassCaptive", true)) }
    fun save() = writeSysString(
        context,
        KEY_DNS,
        dns.put("wifiHost", wifi).put("mobileHost", mobile).put("autoBypassCaptive", captive).toString(),
    )

    HubPage(title = stringResource(R.string.sec2_dns), onBack = onBack) {
        item(key = "private_dns") {
            HubGroup(title = null) {
                HubChoiceRow(
                    title = stringResource(R.string.sec2_dns_wifi),
                    options = (DNS_HOSTS + wifi).distinct().map { it to dnsName(it) },
                    selected = wifi,
                ) {
                    wifi = it
                    save()
                    applyDnsNow(context, it, NetworkCapabilities.TRANSPORT_WIFI)
                }
                HubChoiceRow(
                    title = stringResource(R.string.sec2_dns_mobile),
                    options = (DNS_HOSTS + mobile).distinct().map { it to dnsName(it) },
                    selected = mobile,
                ) {
                    mobile = it
                    save()
                    applyDnsNow(context, it, NetworkCapabilities.TRANSPORT_CELLULAR)
                }
                HubToggleRow(stringResource(R.string.sec2_captive), captive) {
                    captive = it
                    save()
                }
            }
        }
    }
}

/**
 * ZeroOneSmartSystemService sets the DNS when the network changes; this is for the network in use
 * now, and only when it is of the kind the choice is for.
 */
private fun applyDnsNow(context: Context, host: String, transport: Int) {
    if (host.isEmpty()) return
    val cr = context.contentResolver
    runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return
        if (!caps.hasTransport(transport)) return
        when (host) {
            "off" -> Settings.Global.putString(cr, Settings.Global.PRIVATE_DNS_MODE, "off")
            "auto" -> Settings.Global.putString(cr, Settings.Global.PRIVATE_DNS_MODE, "opportunistic")
            else -> {
                Settings.Global.putString(cr, Settings.Global.PRIVATE_DNS_SPECIFIER, host)
                Settings.Global.putString(cr, Settings.Global.PRIVATE_DNS_MODE, "hostname")
            }
        }
    }
}

/** Whether Wi-Fi, Bluetooth or NFC turns itself off. */
internal fun radiosTurnOff(context: Context): Boolean {
    val radio = readSysJson(context, KEY_IDLE_RADIO)
    return radio.optInt("wifiIdleMin", 0) != 0 || radio.optInt("btIdleMin", 0) != 0 ||
        readSysInt(context, KEY_NFC_OFF, 0) != 0
}

/** Wi-Fi, Bluetooth and NFC that turn themselves off when nothing uses them. */
@Composable
fun RadioOffScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val radio = remember { readSysJson(context, KEY_IDLE_RADIO) }
    var wifi by remember { mutableIntStateOf(radio.optInt("wifiIdleMin", 0)) }
    var bluetooth by remember { mutableIntStateOf(radio.optInt("btIdleMin", 0)) }
    var nfc by remember { mutableIntStateOf(readSysInt(context, KEY_NFC_OFF, 0)) }
    fun save() = writeSysString(
        context,
        KEY_IDLE_RADIO,
        radio.put("wifiIdleMin", wifi).put("btIdleMin", bluetooth).toString(),
    )
    val never = 0 to stringResource(R.string.sec2_never)
    @Composable
    fun minutes(vararg values: Int) = values.map { it to stringResource(R.string.sec2_minutes, it) }

    HubPage(title = stringResource(R.string.menu_radio_off), onBack = onBack) {
        item(key = "radio_off") {
            HubGroup(title = null, note = stringResource(R.string.menu_radio_off_note)) {
                HubChoiceRow(stringResource(R.string.sec2_wifi_idle), listOf(never) + minutes(10, 15, 30), wifi) {
                    wifi = it
                    save()
                }
                HubChoiceRow(stringResource(R.string.sec2_bt_idle), listOf(never) + minutes(10, 15, 30), bluetooth) {
                    bluetooth = it
                    save()
                }
                HubChoiceRow(
                    title = stringResource(R.string.sec2_nfc_off),
                    options = listOf(never) + minutes(2, 5, 10) + (-1 to stringResource(R.string.sec2_on_lock)),
                    selected = nfc,
                ) {
                    nfc = it
                    writeSysInt(context, KEY_NFC_OFF, it)
                }
            }
        }
    }
}
