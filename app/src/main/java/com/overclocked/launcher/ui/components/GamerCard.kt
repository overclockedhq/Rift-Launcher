package com.overclocked.launcher.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.GamerCardActivity
import com.overclocked.launcher.MainActivity
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.CcPanelState
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GamerCardStats
import com.overclocked.launcher.data.GamerCardStore
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.ui.theme.clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GamerCardStrip(
    accent: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val model = rememberGamerCardModel(context)
    val name = model.displayName
    val subtitle = stripSubtitle(model)
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Cc.Card2.copy(alpha = 0.72f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .clickable {
                val activity = context.findActivity()
                if (activity == null) {
                    context.startActivity(
                        Intent(context, GamerCardActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                } else {
                    CcPanelState.gamerCardOpen = true
                }
            }
            .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GamerCardAvatar(
            name = name,
            avatarPath = model.profile.avatarPath,
            avatarRevision = model.profile.avatarRevision,
            avatarUrl = model.remoteAvatarUrl,
            accent = accent,
            size = if (compact) 36.dp else 42.dp,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = riftTitle(if (compact) 16f else 18f, 800, Cc.Ink, 1.05f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = sans(12f, 600, Cc.Muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(">", style = sans(18f, 700, accent.copy(alpha = 0.85f)))
    }
}

@Composable
fun GamerCardHost(accent: Color) {
    val open by CcPanelState.gamerCardOpenFlow.collectAsState()
    if (!open) return
    Dialog(
        onDismissRequest = { CcPanelState.gamerCardOpen = false },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        GamerCardExpanded(accent = accent, onClose = { CcPanelState.gamerCardOpen = false })
    }
}

@Composable
fun GamerCardExpanded(
    accent: Color,
    onClose: () -> Unit,
    readOnly: Boolean = false,
    remoteCard: Ochq.GamerCard? = null,
    remoteLoading: Boolean = false,
    remoteError: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val model = rememberGamerCardModel(context)
    var editing by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf(model.displayName) }
    var mottoDraft by remember { mutableStateOf(model.profile.motto) }
    val activity = remember(context) { context.findActivity() }
    val viewingRemote = readOnly || remoteCard != null || remoteLoading || remoteError != null
    val shownName = when {
        remoteCard != null -> remoteCard.displayName.ifBlank { remoteCard.username }
        viewingRemote -> "Gamer Card"
        else -> model.displayName
    }
    val shownMotto = remoteCard?.motto ?: model.profile.motto
    val shownScore = remoteCard?.riftScore ?: model.shownScore
    val shownGames = remoteCard?.gamesPlayed ?: model.shownGames
    val shownPlayMinutes = remoteCard?.playtimeMinutes ?: model.shownPlayMinutes
    val shownRaUser = remoteCard?.raUsername ?: model.shownRaUsername
    val shownRaPoints = remoteCard?.raPoints ?: model.shownRaPoints
    val shownRaLinked = if (remoteCard != null) !remoteCard.raUsername.isNullOrBlank() else model.shownRaLinked
    val shownRetroMinutes = remoteCard?.retroshelfMinutes ?: model.shownRetroMinutes
    val shownRecent = if (remoteCard != null) {
        remoteCard.recentGames.map { game ->
            GamerCardStats.RecentGame(
                id = game.title,
                title = game.title,
                coverPath = null,
                lastPlayedEpochMs = 0L,
                totalMinutes = game.minutes,
                platform = game.platform,
            )
        }
    } else {
        model.shownRecent
    }
    val deviceLine = when {
        remoteCard != null -> remoteCard.username.ifBlank { "Gamer Card" }
        model.syncedDevices > 0 -> "Synced across ${model.syncedDevices} handhelds"
        else -> model.stats.deviceLabel.ifBlank { "This handheld" }
    }

    LaunchedEffect(model.displayName, model.profile.motto, editing) {
        if (!editing) {
            nameDraft = model.profile.displayName.ifBlank { model.displayName }
            mottoDraft = model.profile.motto
        }
    }

    fun onPicked(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            withContext(Dispatchers.IO) { GamerCardStore.saveAvatar(context, uri) }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        onPicked(uri)
    }
    val fallbackPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        onPicked(uri)
    }

    fun pickAvatar() {
        if (activity == null) {
            context.startActivity(
                Intent(context, GamerCardActivity::class.java)
                    .putExtra(GamerCardActivity.EXTRA_PICK_AVATAR, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        val pick = ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)
        if (pick) {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else {
            fallbackPicker.launch("image/*")
        }
    }

    fun openAccounts() {
        onClose()
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_ACCOUNTS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCC08070C))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .width(720.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Cc.Bg.copy(alpha = 0.96f))
                .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(28.dp))
                .clickable { }
                .padding(22.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    GamerCardAvatar(
                        name = shownName,
                        avatarPath = if (viewingRemote) null else model.profile.avatarPath,
                        avatarRevision = model.profile.avatarRevision,
                        avatarUrl = remoteCard?.avatarUrl ?: model.remoteAvatarUrl,
                        accent = accent,
                        size = 84.dp,
                    )
                    if (!viewingRemote) {
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(accent)
                                .clickable { editing = !editing },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("E", style = sans(12f, 800, Color.White))
                        }
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("GAMER CARD", style = mono(11f, 700, accent, 0.14f))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        shownName,
                        style = riftTitle(28f, 800, Cc.Ink, 1.05f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (shownMotto.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(shownMotto, style = sans(14f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(deviceLine, style = sans(13f, 600, Cc.Faint))
                    if (remoteLoading) {
                        Spacer(Modifier.height(4.dp))
                        Text("Loading Gamer Card", style = sans(12f, 600, Cc.Muted))
                    }
                    if (!remoteError.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(remoteError, style = sans(12f, 600, Cc.Muted))
                    }
                }
                Text(
                    "Close",
                    style = sans(13f, 700, Cc.Muted),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Cc.Line, RoundedCornerShape(12.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            if (editing && !viewingRemote) {
                Spacer(Modifier.height(16.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Cc.Card)
                        .padding(14.dp),
                ) {
                    Text("Edit profile", style = sans(14f, 800, Cc.Ink))
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it.take(24) },
                        label = { Text("Gamertag") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors(accent),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = mottoDraft,
                        onValueChange = { mottoDraft = it.replace('\n', ' ').take(80) },
                        label = { Text("Motto (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors(accent),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditChip("Save", accent, filled = true) {
                            GamerCardStore.setDisplayName(context, nameDraft)
                            GamerCardStore.setMotto(context, mottoDraft)
                            editing = false
                        }
                        EditChip("Change photo", accent) { pickAvatar() }
                        if (model.profile.avatarPath != null) {
                            EditChip("Reset avatar", accent) { GamerCardStore.clearAvatar(context) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("LIVE STATS", style = mono(11f, 700, accent, 0.14f))
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(
                    label = "Rift Score",
                    value = "%,d".format(java.util.Locale.US, shownScore),
                    detail = if (viewingRemote || model.usingMerged) {
                        "$shownGames games"
                    } else {
                        "${model.stats.milestonesUnlocked} milestones, $shownGames games"
                    },
                    accent = accent,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    label = "RetroAchievements",
                    value = if (shownRaLinked) {
                        "%,d".format(java.util.Locale.US, shownRaPoints)
                    } else {
                        "Not linked"
                    },
                    detail = if (shownRaLinked) {
                        shownRaUser ?: "Linked"
                    } else {
                        "Tap to open Accounts"
                    },
                    accent = accent,
                    modifier = Modifier.weight(1f),
                    onClick = if (shownRaLinked || viewingRemote) null else ({ openAccounts() }),
                )
                StatTile(
                    label = "Retroshelf",
                    value = if (model.usingMerged || viewingRemote || model.stats.retroshelfLinked) {
                        GamerCardStats.formatPlaytime(shownRetroMinutes)
                    } else {
                        "Not linked"
                    },
                    detail = if (model.stats.retroshelfLinked && !model.usingMerged && !viewingRemote) {
                        "${model.stats.sessionCount} sessions"
                    } else {
                        GamerCardStats.formatPlaytime(shownPlayMinutes) + " tracked"
                    },
                    accent = accent,
                    modifier = Modifier.weight(1f),
                    onClick = if (model.stats.retroshelfLinked || viewingRemote || model.usingMerged) null else ({ openAccounts() }),
                )
            }

            Spacer(Modifier.height(18.dp))
            Text("RECENTLY PLAYED", style = mono(11f, 700, accent, 0.14f))
            Spacer(Modifier.height(8.dp))
            if (shownRecent.isEmpty()) {
                Text("No recent sessions yet.", style = sans(13f, 600, Cc.Muted))
            } else {
                val shown = shownRecent.take(6)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    shown.forEach { game ->
                        RecentCover(game = game, accent = accent, modifier = Modifier.weight(1f))
                    }
                    repeat((4 - shown.size).coerceAtLeast(0)) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("B or Back closes this card.", style = sans(12f, 600, Cc.Faint))
        }
    }
}

private data class GamerCardModel(
    val profile: GamerCardStore.Profile,
    val stats: GamerCardStats.Snapshot,
    val displayName: String,
    val merged: Ochq.GamerCard?,
    val usingMerged: Boolean,
    val syncedDevices: Int,
    val remoteAvatarUrl: String?,
    val shownScore: Int,
    val shownGames: Int,
    val shownPlayMinutes: Int,
    val shownRaLinked: Boolean,
    val shownRaUsername: String?,
    val shownRaPoints: Int,
    val shownRetroMinutes: Int,
    val shownRecent: List<GamerCardStats.RecentGame>,
)

@Composable
private fun rememberGamerCardModel(context: Context): GamerCardModel {
    val profile by GamerCardStore.profile.collectAsState()
    val raUsername by RetroAchievements.username.collectAsState()
    val ochqState by Ochq.state.collectAsState()
    val merged by Ochq.card.collectAsState()
    var stats by remember { mutableStateOf(GamerCardStats.Snapshot()) }
    LaunchedEffect(Unit) { Ochq.init(context) }
    LaunchedEffect(profile, raUsername) {
        stats = withContext(Dispatchers.IO) { GamerCardStats.load(context) }
    }
    val displayName = GamerCardStore.resolvedDisplayName(
        profile = profile,
        launcherUserName = stats.launcherUserName,
        raUsername = raUsername,
        context = context,
    )
    val usingMerged = ochqState.linked && ochqState.syncGamerCard && merged != null
    val card = merged
    val shownRecent = if (usingMerged && card != null) {
        card.recentGames.map { game ->
            GamerCardStats.RecentGame(
                id = game.title,
                title = game.title,
                coverPath = stats.recent.firstOrNull { it.title == game.title }?.coverPath,
                lastPlayedEpochMs = 0L,
                totalMinutes = game.minutes,
                platform = game.platform,
            )
        }
    } else {
        stats.recent
    }
    return GamerCardModel(
        profile = profile,
        stats = stats,
        displayName = displayName,
        merged = card,
        usingMerged = usingMerged,
        syncedDevices = if (usingMerged) card?.devices?.size ?: 0 else 0,
        remoteAvatarUrl = if (ochqState.linked) card?.avatarUrl else null,
        shownScore = if (usingMerged && card != null) card.riftScore else stats.riftScore,
        shownGames = if (usingMerged && card != null) card.gamesPlayed else stats.gamesPlayed,
        shownPlayMinutes = if (usingMerged && card != null) card.playtimeMinutes else stats.totalPlayMinutes,
        shownRaLinked = if (usingMerged && card != null) !card.raUsername.isNullOrBlank() else stats.raLinked,
        shownRaUsername = if (usingMerged && card != null) card.raUsername else stats.raUsername,
        shownRaPoints = if (usingMerged && card != null) card.raPoints else (stats.raPoints ?: stats.raUnlockedCount),
        shownRetroMinutes = if (usingMerged && card != null) card.retroshelfMinutes else stats.totalPlayMinutes,
        shownRecent = shownRecent,
    )
}

private fun stripSubtitle(model: GamerCardModel): String {
    val score = "Rift Score ${"%,d".format(java.util.Locale.US, model.shownScore)}"
    val extra = when {
        model.usingMerged && model.syncedDevices > 0 -> "Synced across ${model.syncedDevices} handhelds"
        model.shownRaLinked -> model.shownRaUsername ?: "RA linked"
        model.stats.retroshelfLinked -> GamerCardStats.formatPlaytime(model.shownPlayMinutes)
        model.shownPlayMinutes > 0 -> GamerCardStats.formatPlaytime(model.shownPlayMinutes)
        else -> "Local profile"
    }
    return "$score  |  $extra"
}

@Composable
private fun GamerCardAvatar(
    name: String,
    avatarPath: String?,
    avatarRevision: Int,
    accent: Color,
    size: Dp,
    avatarUrl: String? = null,
) {
    val context = LocalContext.current
    remember(avatarPath, avatarRevision) {
        if (avatarPath != null) ArtworkCache.evict(avatarPath)
        avatarRevision
    }
    val localBitmap = rememberArtworkBitmap(context, avatarPath, maxDim = 256)
    var remoteBitmap by remember(avatarUrl) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(avatarUrl, avatarPath) {
        remoteBitmap = if (avatarPath == null && !avatarUrl.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                com.overclocked.launcher.data.RemoteImageCache.bitmap(context, avatarUrl, 256)
                    ?.asImageBitmap()
            }
        } else {
            null
        }
    }
    val bitmap = localBitmap ?: remoteBitmap
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .border(2.dp, accent.copy(alpha = 0.7f), CircleShape)
            .background(Cc.Card2),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null && avatarPath != null) {
            Image(
                bitmap = bitmap,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                GamerCardStore.monogram(name),
                style = riftTitle((size.value * 0.34f), 800, accent, 1f),
            )
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Cc.Card)
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
    ) {
        Text(label.uppercase(), style = mono(10f, 700, accent, 0.12f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(value, style = riftTitle(20f, 800, Cc.Ink, 1.05f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(detail, style = sans(12f, 600, Cc.Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RecentCover(
    game: GamerCardStats.RecentGame,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cover = rememberArtworkBitmap(context, game.coverPath, maxDim = 256)
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Cc.Card2)
                .border(1.dp, accent.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                Image(
                    bitmap = cover,
                    contentDescription = game.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(GamerCardStore.monogram(game.title), style = sans(16f, 800, accent))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(game.title, style = sans(12f, 700, Cc.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            GamerCardStats.formatPlaytime(game.totalMinutes),
            style = sans(11f, 600, Cc.Muted),
            maxLines = 1,
        )
    }
}

@Composable
private fun EditChip(label: String, accent: Color, filled: Boolean = false, onClick: () -> Unit) {
    Text(
        label,
        style = sans(13f, 700, if (filled) Color.White else Cc.Ink),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (filled) accent else Cc.Card2)
            .border(1.dp, if (filled) accent else Cc.Line, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun fieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Cc.Ink,
    unfocusedTextColor = Cc.Ink,
    focusedBorderColor = accent,
    unfocusedBorderColor = Cc.Line,
    cursorColor = accent,
    focusedLabelColor = accent,
    unfocusedLabelColor = Cc.Muted,
)

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

@Composable
fun FriendGamerCardDialog(
    accent: Color,
    username: String,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var card by remember(username) { mutableStateOf<Ochq.GamerCard?>(null) }
    var loading by remember(username) { mutableStateOf(true) }
    var error by remember(username) { mutableStateOf<String?>(null) }
    LaunchedEffect(username) {
        loading = true
        error = null
        val result = Ochq.fetchCard(context, username)
        loading = false
        result.fold(
            onSuccess = { card = it },
            onFailure = { error = it.message ?: "Could not open that Gamer Card" },
        )
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        GamerCardExpanded(
            accent = accent,
            onClose = onClose,
            readOnly = true,
            remoteCard = card,
            remoteLoading = loading,
            remoteError = error,
        )
    }
}
