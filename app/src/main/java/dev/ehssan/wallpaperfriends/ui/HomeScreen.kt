package dev.ehssan.wallpaperfriends.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import android.graphics.BitmapFactory
import android.util.Base64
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.ehssan.wallpaperfriends.AppViewModel
import dev.ehssan.wallpaperfriends.R
import dev.ehssan.wallpaperfriends.UiMessage
import dev.ehssan.wallpaperfriends.model.FriendUi
import dev.ehssan.wallpaperfriends.model.PendingRequestUi
import dev.ehssan.wallpaperfriends.model.TrustLevel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: AppViewModel) {
    val inviteCode by viewModel.inviteCode.collectAsState()
    val friends by viewModel.friends.collectAsState()
    val manualApprovals by viewModel.manualApprovals.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val message by viewModel.message.collectAsState()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var targetFriendForSend by remember { mutableStateOf<String?>(null) }
    val pickImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val friendUid = targetFriendForSend
        if (uri != null && friendUid != null) {
            viewModel.sendWallpaper(friendUid, uri)
        }
        targetFriendForSend = null
    }

    LaunchedEffect(message) {
        val m = message
        if (m != null) {
            val text = when (m) {
                is UiMessage.Info -> m.text
                is UiMessage.ErrorText -> m.text
            }
            scope.launch { snackbarHostState.showSnackbar(text) }
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.app_name)) })
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    InviteCodeCard(inviteCode = inviteCode, onShare = { code ->
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, code)
                        }
                        context.startActivity(Intent.createChooser(intent, null))
                    })
                }
                item {
                    AddFriendCard(onAdd = { code, nickname -> viewModel.addFriend(code, nickname) })
                }
                if (manualApprovals.isNotEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.pending_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(manualApprovals, key = { it.id }) { request ->
                        PendingRequestCard(
                            request = request,
                            onAccept = { viewModel.respond(request, true) },
                            onReject = { viewModel.respond(request, false) }
                        )
                    }
                }
                item {
                    Text(
                        stringResource(R.string.friends_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (friends.isEmpty()) {
                    item { EmptyFriendsHint() }
                } else {
                    items(friends, key = { it.uid }) { friend ->
                        FriendRow(
                            friend = friend,
                            onTrustChange = { trust -> viewModel.setTrust(friend.uid, trust) },
                            onSend = {
                                targetFriendForSend = friend.uid
                                pickImageLauncher.launch("image/*")
                            },
                            onRemove = { viewModel.removeFriend(friend.uid) }
                        )
                    }
                }
                item { Spacer(Modifier.height(4.dp)) }
                item {
                    Text(
                        stringResource(R.string.background_check_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (busy) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Composable
private fun InviteCodeCard(inviteCode: String?, onShare: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.your_code_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.your_code_hint), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    inviteCode ?: "……",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { inviteCode?.let { clipboard.setText(AnnotatedString(it)) } }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy_code))
                }
                IconButton(onClick = { inviteCode?.let(onShare) }) {
                    Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share_code))
                }
            }
        }
    }
}

@Composable
private fun AddFriendCard(onAdd: (String, String) -> Unit) {
    var code by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.add_friend_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase() },
                label = { Text(stringResource(R.string.add_friend_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = nickname,
                onValueChange = { nickname = it },
                label = { Text(stringResource(R.string.nickname_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    onAdd(code, nickname)
                    code = ""
                    nickname = ""
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.add))
            }
        }
    }
}

@Composable
private fun PendingRequestCard(request: PendingRequestUi, onAccept: () -> Unit, onReject: () -> Unit) {
    val thumbnail = remember(request.id) {
        val bytes = Base64.decode(request.imageBase64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(R.string.pending_from, request.fromNickname),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAccept, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.accept))
                }
                Button(onClick = onReject, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.reject))
                }
            }
        }
    }
}

@Composable
private fun FriendRow(
    friend: FriendUi,
    onTrustChange: (TrustLevel) -> Unit,
    onSend: () -> Unit,
    onRemove: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    friend.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.Medium
                )
                IconButton(onClick = onSend) {
                    Icon(Icons.Filled.Send, contentDescription = stringResource(R.string.send_wallpaper))
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.remove_friend))
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Color(0x14000000))
            Text(
                stringResource(R.string.trust_label, friend.displayName),
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (friend.trust == TrustLevel.AUTO_APPLY) stringResource(R.string.trust_auto) else stringResource(R.string.trust_approval),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = friend.trust == TrustLevel.AUTO_APPLY,
                    onCheckedChange = { checked ->
                        onTrustChange(if (checked) TrustLevel.AUTO_APPLY else TrustLevel.REQUIRES_APPROVAL)
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyFriendsHint() {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.no_friends_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.no_friends_hint), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
