package com.shieldguard.app.ui

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shieldguard.app.data.BlockCategory
import com.shieldguard.app.data.ShieldPrefs
import com.shieldguard.app.data.ShieldState
import com.shieldguard.app.vpn.ShieldVpnService
import kotlinx.coroutines.delay
import java.util.Locale

data class InstalledAppItem(
    val name: String,
    val packageName: String
)

@Composable
fun ShieldApp(
    onRequestStartShield: () -> Unit
) {
    val context = LocalContext.current
    val shieldState by ShieldPrefs.state.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showExplainerDialog by remember { mutableStateOf(false) }

    if (showExplainerDialog) {
        AlertDialog(
            onDismissRequest = { showExplainerDialog = false },
            containerColor = CardDark,
            title = {
                Text("On-Device Privacy Shield", color = TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Android will ask to allow a 'VPN connection'. ShieldGuard uses this strictly as a local filter inside your phone. No remote servers, no location change, and nothing leaves your phone.",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExplainerDialog = false
                        onRequestStartShield()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                ) {
                    Text("Continue", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExplainerDialog = false }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }

    Scaffold(
        containerColor = AmoledBlack,
        bottomBar = {
            NavigationBar(containerColor = SurfaceDark, tonalElevation = 0.dp) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Shield, contentDescription = "Overview") },
                    label = { Text("Overview") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AccentViolet,
                        selectedTextColor = AccentViolet,
                        indicatorColor = AccentVioletSoft,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Apps, contentDescription = "Apps") },
                    label = { Text("Apps") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AccentViolet,
                        selectedTextColor = AccentViolet,
                        indicatorColor = AccentVioletSoft,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AccentViolet,
                        selectedTextColor = AccentViolet,
                        indicatorColor = AccentVioletSoft,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    )
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                0 -> OverviewScreen(
                    state = shieldState,
                    onToggleShield = {
                        if (shieldState.isRunning) {
                            ShieldVpnService.sendAction(context, ShieldVpnService.ACTION_STOP)
                        } else {
                            showExplainerDialog = true
                        }
                    },
                    onPause10Min = {
                        ShieldVpnService.sendAction(context, ShieldVpnService.ACTION_PAUSE_10M)
                    },
                    onResumeNow = {
                        onRequestStartShield()
                    }
                )
                1 -> AppsScreen(state = shieldState)
                else -> SettingsScreen(
                    state = shieldState,
                    onResetStats = { ShieldPrefs.resetStats(context) }
                )
            }
        }
    }
}

@Composable
private fun OverviewScreen(
    state: ShieldState,
    onToggleShield: () -> Unit,
    onPause10Min: () -> Unit,
    onResumeNow: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val isPaused = !state.isRunning && state.pauseUntilMillis > nowMillis

    LaunchedEffect(state.pauseUntilMillis, state.isRunning) {
        while (!state.isRunning && state.pauseUntilMillis > System.currentTimeMillis()) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
        nowMillis = System.currentTimeMillis()
    }

    val remainingSec = ((state.pauseUntilMillis - nowMillis) / 1000L).coerceAtLeast(0L)
    val countdownText = String.format(Locale.US, "%d:%02d", remainingSec / 60, remainingSec % 60)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ShieldGuard", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Surface(
                    color = AccentVioletSoft,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, AccentViolet.copy(alpha = 0.4f))
                ) {
                    Text(
                        "On-Device DNS",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        color = Color(0xFFC4B5FD),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val buttonColors = when {
                    state.isRunning -> listOf(AccentViolet, Color(0xFF4F46E5))
                    isPaused -> listOf(AccentAmber, Color(0xFFEA580C))
                    else -> listOf(Color(0xFF27272A), Color(0xFF18181B))
                }
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(buttonColors))
                        .border(2.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable { onToggleShield() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.Pause else Icons.Rounded.Shield,
                        contentDescription = "Toggle Shield",
                        tint = Color.White,
                        modifier = Modifier.size(54.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = when {
                        state.isRunning -> "Shield is ON"
                        isPaused -> "Paused • Resumes in $countdownText"
                        else -> "Protection is OFF"
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        state.isRunning -> TextPrimary
                        isPaused -> AccentAmber
                        else -> TextMuted
                    }
                )
                Text(
                    text = if (state.isRunning) "Tap button to turn off" else "Tap button to enable protection",
                    fontSize = 12.sp,
                    color = TextMuted
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (state.isRunning) {
                    OutlinedButton(
                        onClick = onPause10Min,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, CardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = CardDark)
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pause 10 min (bKash / Bank)", color = TextPrimary, fontSize = 12.sp)
                    }
                } else if (isPaused) {
                    Button(
                        onClick = onResumeNow,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentAmber)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Resume now", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Stats Card
        item {
            Surface(
                color = CardDark,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Blocked Requests", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Text(
                            String.format(Locale.US, "%.1f MB saved", state.estimatedDataSavedMb),
                            fontSize = 12.sp,
                            color = AccentEmerald,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Trackers", state.trackersBlocked, AccentViolet, Modifier.weight(1f))
                        StatTile("Ads", state.adsBlocked, AccentSky, Modifier.weight(1f))
                        StatTile("Scams", state.scamsBlocked, AccentRed, Modifier.weight(1f))
                    }
                }
            }
        }

        // Recent Blocked Domains
        item {
            Text("Recently Blocked", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
        }

        if (state.recentBlocked.isEmpty()) {
            item {
                Surface(
                    color = CardDark,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Turn Shield ON and use your apps to see blocked trackers and ads here.",
                        modifier = Modifier.padding(16.dp),
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                }
            }
        } else {
            items(state.recentBlocked) { entry ->
                Surface(
                    color = CardDark,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.company, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text(entry.domain, fontSize = 11.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        val badgeColor = when (entry.category) {
                            BlockCategory.TRACKER -> AccentViolet
                            BlockCategory.AD -> AccentSky
                            BlockCategory.SCAM -> AccentRed
                        }
                        Text("${entry.count}x", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = badgeColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, count: Int, dotColor: Color, modifier: Modifier = Modifier) {
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                Text(label, fontSize = 11.sp, color = TextMuted)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(count.toString(), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        }
    }
}

@Composable
private fun AppsScreen(state: ShieldState) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) } // 0=All, 1=Protected, 2=Paused

    val installedApps = remember {
        val pm = context.packageManager
        pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != context.packageName }
            .map {
                InstalledAppItem(
                    name = pm.getApplicationLabel(it).toString(),
                    packageName = it.packageName
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val filtered = installedApps.filter { app ->
        val isPaused = state.pausedPackages.contains(app.packageName)
        val matchesFilter = when (filter) {
            1 -> !isPaused
            2 -> isPaused
            else -> true
        }
        val matchesQuery = search.isBlank() ||
            app.name.contains(search, ignoreCase = true) ||
            app.packageName.contains(search, ignoreCase = true)
        matchesFilter && matchesQuery
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text("Manage Apps", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        Text("bKash, Nagad & Rocket are pre-paused by default", fontSize = 12.sp, color = TextMuted)

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search apps...", color = TextMuted, fontSize = 13.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardDark,
                unfocusedContainerColor = CardDark,
                focusedBorderColor = AccentViolet,
                unfocusedBorderColor = CardBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Protected", "Paused").forEachIndexed { idx, title ->
                FilterChip(
                    selected = filter == idx,
                    onClick = { filter = idx },
                    label = { Text(title, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentViolet,
                        selectedLabelColor = Color.White,
                        containerColor = CardDark,
                        labelColor = TextMuted
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.packageName }) { app ->
                val isProtected = !state.pausedPackages.contains(app.packageName)
                Surface(
                    color = CardDark,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(app.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.packageName, fontSize = 11.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Switch(
                            checked = isProtected,
                            onCheckedChange = {
                                ShieldPrefs.toggleAppPaused(context, app.packageName)
                                ShieldVpnService.sendAction(context, ShieldVpnService.ACTION_RELOAD)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AccentViolet,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = Color(0xFF27272A)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    state: ShieldState,
    onResetStats: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)

        Surface(
            color = CardDark,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(18.dp))
                    Text("100% On-Device Privacy", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                }
                Text(
                    "ShieldGuard filters tracker, ad, and phishing DNS lookups locally inside your phone. No user account, no analytics, and no remote VPN server.",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Text(
                    "Total blocked so far: ${state.totalBlocked}",
                    color = AccentViolet,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }
        }

        OutlinedButton(
            onClick = onResetStats,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Reset Blocked Counters", color = AccentRed)
        }

        Text("ShieldGuard v0.1.1 • Starter Build", fontSize = 11.sp, color = TextMuted)
    }
}
