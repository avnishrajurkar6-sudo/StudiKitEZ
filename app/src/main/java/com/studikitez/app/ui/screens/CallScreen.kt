package com.studikitez.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studikitez.app.calls.CallManager
import com.studikitez.app.calls.CallParticipant
import com.studikitez.app.calls.CallState
import com.studikitez.app.data.CallInvite
import com.studikitez.app.ui.MainViewModel
import com.studikitez.app.ui.components.Avatar
import kotlinx.coroutines.delay

private val CallBg = Color(0xFF07070D)
private val CallCard = Color(0xFF12121C)
private val CallAccent = Color(0xFF8B93FF)

@Composable
fun CallScreen(vm: MainViewModel, invite: CallInvite, onFinished: () -> Unit) {
  val ui by vm.ui.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val uid = ui.session.uid
  val selfName = ui.profile?.displayName ?: ui.session.name

  if (uid.isBlank()) {
    EndCard(title = "Session ended", subtitle = "Sign in again to make calls.", onDone = onFinished)
    return
  }

  val needed = remember(invite.video) {
    buildList {
      add(Manifest.permission.RECORD_AUDIO)
      if (invite.video) add(Manifest.permission.CAMERA)
    }
  }
  fun granted(): Boolean = needed.all {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
  }
  var permissions by remember { mutableStateOf(granted()) }
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
    permissions = result.values.all { it }
  }

  val manager = remember(invite.callId, uid) {
    CallManager(context, invite, uid, selfName, invite.video)
  }
  val state by manager.state.collectAsStateWithLifecycle()

  val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
    if (ok) manager.enableVideo() else vm.toast("Allow camera access to switch to video")
  }

  fun switchToVideo() {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
      manager.enableVideo()
    } else {
      cameraPermission.launch(Manifest.permission.CAMERA)
    }
  }

  LaunchedEffect(permissions) {
    if (permissions) manager.start()
  }
  DisposableEffect(manager) {
    onDispose { runCatching { manager.close() } }
  }

  if (!permissions) {
    Box(Modifier.fillMaxSize().background(CallBg), contentAlignment = Alignment.Center) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(28.dp)) {
        Avatar(name = invite.fromName.ifBlank { "Call" }, size = 84.dp)
        Spacer(Modifier.height(18.dp))
        Text("Microphone access is needed", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(
          "Calls need your microphone${if (invite.video) " and camera" else ""} to connect. Nothing is recorded.",
          color = Color.White.copy(alpha = 0.65f), textAlign = TextAlign.Center, fontSize = 12.5.sp,
          modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = { launcher.launch(needed.toTypedArray()) }, shape = RoundedCornerShape(16.dp)) {
          Text("Allow and join", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onFinished) { Text("Not now", color = Color.White.copy(alpha = 0.6f)) }
      }
    }
    return
  }

  val showIncoming = invite.incoming && state.status == "ringing" && state.startedAt == 0L

  AnimatedContent(
    targetState = when {
      state.status == "ended" -> "ended"
      showIncoming -> "incoming"
      else -> "call"
    },
    transitionSpec = { fadeIn(tween(280)) + scaleIn(tween(280), initialScale = 0.96f) togetherWith fadeOut(tween(180)) },
    label = "call-stage",
    modifier = Modifier.fillMaxSize().background(CallBg),
  ) { stage ->
    when (stage) {
      "ended" -> EndCard(title = "Call ended", subtitle = "The room is closed.", onDone = onFinished)
      "incoming" -> IncomingCard(
        name = invite.fromName.ifBlank { "Learner" },
        video = invite.video,
        onAccept = { manager.accept() },
        onDecline = {
          manager.decline()
          onFinished()
        },
      )
      else -> CallBody(
        videoMode = state.videoMode,
        state = state,
        title = if (invite.incoming) invite.fromName else state.participants.firstOrNull()?.name ?: invite.fromName,
        muted = state.muted,
        cameraOn = state.cameraOn,
        speaker = state.speaker,
        onMute = { manager.toggleMute() },
        onCamera = { manager.toggleCamera() },
        onSpeaker = { manager.toggleSpeaker() },
        onSwitch = { manager.switchCamera() },
        onSwitchToVideo = { switchToVideo() },
        onEnd = {
          manager.end()
          onFinished()
        },
      )
    }
  }
}

@Composable
private fun CallBody(
  videoMode: Boolean,
  state: CallState,
  title: String,
  muted: Boolean,
  cameraOn: Boolean,
  speaker: Boolean,
  onMute: () -> Unit,
  onCamera: () -> Unit,
  onSpeaker: () -> Unit,
  onSwitch: () -> Unit,
  onSwitchToVideo: () -> Unit,
  onEnd: () -> Unit,
) {
  val now by produceState(System.currentTimeMillis(), state.startedAt) {
    while (true) {
      value = System.currentTimeMillis()
      delay(1000)
    }
  }
  val elapsed = if (state.startedAt > 0) ((now - state.startedAt) / 1000).coerceAtLeast(0) else 0L
  val timer = String.format(java.util.Locale.US, "%02d:%02d", elapsed / 60, elapsed % 60)
  val pulse = rememberInfiniteTransition(label = "call-pulse")
  val dotAlpha by pulse.animateFloat(
    0.25f, 1f,
    infiniteRepeatable(tween(850, easing = LinearEasing), RepeatMode.Reverse),
    label = "call-dot",
  )

  Box(Modifier.fillMaxSize()) {
    Box(
      Modifier.size(360.dp).align(Alignment.TopEnd).padding(top = 20.dp)
        .graphicsLayer { alpha = 0.07f; translationX = 120f; translationY = -120f }
        .clip(CircleShape).background(CallAccent)
    )
    Box(
      Modifier.size(320.dp).align(Alignment.BottomStart)
        .graphicsLayer { alpha = 0.06f; translationX = -120f; translationY = 110f }
        .clip(CircleShape).background(CallAccent)
    )

    Column(Modifier.fillMaxSize()) {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(Modifier.weight(1f)) {
          Text(
            title.ifBlank { "Call" },
            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              Modifier.size(7.dp).clip(CircleShape)
                .background(if (state.startedAt > 0) Color(0xFF3EE08F) else CallAccent)
                .graphicsLayer { alpha = if (state.startedAt > 0) 1f else dotAlpha }
            )
            Spacer(Modifier.width(6.dp))
            Text(
              when {
                state.startedAt > 0 -> "$timer · ${state.participants.size + 1} in the room"
                state.status == "ringing" -> "Ringing…"
                else -> "Connecting…"
              },
              color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp,
            )
          }
        }
        Text(
          if (videoMode) "Video call" else "Voice call",
          color = if (videoMode) CallAccent else Color.White.copy(alpha = 0.75f),
          fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
          modifier = Modifier.clip(RoundedCornerShape(50))
            .background(if (videoMode) CallAccent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.10f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        )
      }

      Box(Modifier.weight(1f).fillMaxWidth()) {
        if (videoMode) {
          val remote = state.participants.filter { it.renderer != null }
          if (remote.isNotEmpty()) {
            Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
              remote.chunked(if (remote.size > 1) 2 else 1).forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  row.forEach { participant ->
                    RemoteTile(participant, Modifier.weight(1f).fillMaxSize())
                  }
                  if (row.size == 1 && remote.size > 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
              }
            }
          } else {
            VoiceStage(title = title, status = if (state.startedAt > 0) timer else "Waiting for the other person…", subtle = "Camera is on")
          }
          if (cameraOn) {
            state.local?.let { renderer ->
              Box(
                Modifier.align(Alignment.TopEnd).padding(14.dp).size(width = 104.dp, height = 148.dp)
                  .clip(RoundedCornerShape(20.dp)).background(Color.Black)
                  .border(1.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
              ) {
                AndroidView(factory = { renderer }, modifier = Modifier.fillMaxSize())
              }
            }
          }
        } else {
          VoiceStage(
            title = title,
            status = if (state.startedAt > 0) timer else "Waiting for the other person…",
            subtle = "Voice call · tap below to add video",
          )
        }

        if (state.error != null) {
          Box(Modifier.align(Alignment.BottomCenter).padding(14.dp)) {
            Text(
              state.error ?: "",
              color = Color.White, fontSize = 11.sp,
              modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xCCB3261E)).padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
      }

      if (!videoMode) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.Center) {
          SwitchToVideoButton(onClick = onSwitchToVideo)
        }
      }

      Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CallButton(
          if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
          if (muted) "Unmute" else "Mute",
          active = muted, onClick = onMute,
        )
        if (videoMode) {
          CallButton(
            if (cameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
            "Camera", active = !cameraOn, onClick = onCamera,
          )
        }
        CallButton(
          if (speaker) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
          "Speaker", active = speaker, onClick = onSpeaker,
        )
        if (videoMode) {
          CallButton(Icons.Rounded.Cameraswitch, "Flip", onClick = onSwitch)
        } else {
          CallButton(Icons.Rounded.Videocam, "Video", onClick = onSwitchToVideo)
        }
        CallButton(Icons.Rounded.CallEnd, "End", danger = true, onClick = onEnd)
      }
    }
  }
}

@Composable
private fun VoiceStage(title: String, status: String, subtle: String) {
  val rings = rememberInfiniteTransition(label = "voice-rings")
  val ring1 by rings.animateFloat(
    0f, 1f,
    infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Restart),
    label = "ring1",
  )
  val ring2 by rings.animateFloat(
    0f, 1f,
    infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing, delayMillis = 700), RepeatMode.Restart),
    label = "ring2",
  )
  val bob by rings.animateFloat(
    0f, 1f,
    infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "bob",
  )

  Column(
    Modifier.fillMaxSize(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(Modifier.size(210.dp), contentAlignment = Alignment.Center) {
      listOf(ring1, ring2).forEach { progress ->
        Box(
          Modifier.size(150.dp).graphicsLayer {
            val s = 0.9f + progress * 0.65f
            scaleX = s
            scaleY = s
            alpha = (1f - progress) * 0.45f
          }.clip(CircleShape).border(1.5.dp, CallAccent, CircleShape)
        )
      }
      Box(Modifier.graphicsLayer { translationY = (bob - 0.5f) * -10f }) {
        Avatar(name = title.ifBlank { "S" }, size = 124.dp)
      }
    }
    Spacer(Modifier.height(8.dp))
    Text(title.ifBlank { "Call" }, color = Color.White, fontWeight = FontWeight.Black, fontSize = 26.sp)
    Spacer(Modifier.height(6.dp))
    Text(status, color = CallAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    Text(subtle, color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
  }
}

@Composable
private fun SwitchToVideoButton(onClick: () -> Unit) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by animateFloatAsState(
    if (pressed) 0.95f else 1f,
    spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
    label = "switch-video-scale",
  )
  Row(
    Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
      .clip(RoundedCornerShape(50))
      .background(CallAccent.copy(alpha = 0.18f))
      .border(1.dp, CallAccent.copy(alpha = 0.45f), RoundedCornerShape(50))
      .clickable(interactionSource = interaction, indication = null, onClick = onClick)
      .padding(horizontal = 18.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = CallAccent, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
    Text("Switch to video", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
  }
}

@Composable
private fun RemoteTile(participant: CallParticipant, modifier: Modifier = Modifier) {
  Box(modifier.clip(RoundedCornerShape(22.dp)).background(CallCard)) {
    participant.renderer?.let { renderer ->
      AndroidView(factory = { renderer }, modifier = Modifier.fillMaxSize())
    }
    Text(
      participant.name,
      color = Color.White, fontSize = 10.5.sp,
      modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
        .clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.48f))
        .padding(horizontal = 7.dp, vertical = 3.dp),
    )
  }
}

@Composable
private fun CallButton(
  icon: ImageVector,
  label: String,
  active: Boolean = false,
  danger: Boolean = false,
  onClick: () -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by animateFloatAsState(
    if (pressed) 0.88f else 1f,
    spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
    label = "call-btn-$label",
  )
  val bg = when {
    danger -> Color(0xFFE23B45)
    active -> Color.White
    else -> Color.White.copy(alpha = 0.12f)
  }
  val fg = when {
    danger -> Color.White
    active -> Color(0xFF0B0B0F)
    else -> Color.White
  }
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      Modifier.size(54.dp).graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(CircleShape).background(bg)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(23.dp))
    }
    Text(label, color = Color.White.copy(alpha = 0.58f), fontSize = 9.5.sp, modifier = Modifier.padding(top = 6.dp))
  }
}

@Composable
private fun IncomingCard(name: String, video: Boolean, onAccept: () -> Unit, onDecline: () -> Unit) {
  val pulse = rememberInfiniteTransition(label = "incoming-rings")
  val ring1 by pulse.animateFloat(
    0f, 1f,
    infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Restart),
    label = "in-ring1",
  )
  val ring2 by pulse.animateFloat(
    0f, 1f,
    infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing, delayMillis = 600), RepeatMode.Restart),
    label = "in-ring2",
  )
  val enterScale by animateFloatAsState(
    targetValue = 1f,
    animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
    label = "incoming-enter",
  )

  Box(Modifier.fillMaxSize().background(CallBg)) {
    Box(
      Modifier.size(340.dp).align(Alignment.TopCenter)
        .graphicsLayer { alpha = 0.08f; translationY = -110f }
        .clip(CircleShape).background(CallAccent)
    )
    Column(
      Modifier.fillMaxSize().padding(30.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
        listOf(ring1, ring2).forEach { progress ->
          Box(
            Modifier.size(150.dp).graphicsLayer {
              val s = 0.9f + progress * 0.7f
              scaleX = s
              scaleY = s
              alpha = (1f - progress) * 0.5f
            }.clip(CircleShape).border(1.5.dp, CallAccent, CircleShape)
          )
        }
        Box(Modifier.graphicsLayer { scaleX = enterScale; scaleY = enterScale }) {
          Avatar(name = name, size = 120.dp)
        }
      }
      Spacer(Modifier.height(10.dp))
      Text("Incoming ${if (video) "video" else "voice"} call", color = CallAccent, fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold)
      Spacer(Modifier.height(6.dp))
      Text(name.ifBlank { "Learner" }, color = Color.White, fontWeight = FontWeight.Black, fontSize = 30.sp, textAlign = TextAlign.Center)
      Spacer(Modifier.height(56.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(54.dp)) {
        IncomingAction(
          icon = Icons.Rounded.CallEnd, label = "Decline",
          bg = Color(0xFFE23B45), onClick = onDecline,
        )
        IncomingAction(
          icon = Icons.Rounded.Call, label = "Accept",
          bg = Color(0xFF2BB673), onClick = onAccept,
          pulse = true,
        )
      }
    }
  }
}

@Composable
private fun IncomingAction(
  icon: ImageVector,
  label: String,
  bg: Color,
  onClick: () -> Unit,
  pulse: Boolean = false,
) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by animateFloatAsState(
    if (pressed) 0.88f else 1f,
    spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
    label = "incoming-$label",
  )
  val float by rememberInfiniteTransition(label = "float-$label").animateFloat(
    0f, 1f,
    infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "float-$label",
  )
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      Modifier.size(70.dp).graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationY = if (pulse) (float - 0.5f) * -8f else 0f
      }.clip(CircleShape).background(bg)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(30.dp))
    }
    Text(label, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
  }
}

@Composable
private fun EndCard(title: String, subtitle: String, onDone: () -> Unit) {
  Box(Modifier.fillMaxSize().background(CallBg), contentAlignment = Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Box(
        Modifier.size(74.dp).clip(CircleShape).background(CallCard),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Rounded.CallEnd, contentDescription = null, tint = Color(0xFFE23B45), modifier = Modifier.size(32.dp))
      }
      Spacer(Modifier.height(16.dp))
      Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
      Text(subtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
      Spacer(Modifier.height(20.dp))
      Button(onClick = onDone, shape = RoundedCornerShape(16.dp), modifier = Modifier.height(48.dp)) {
        Text("Done", fontWeight = FontWeight.Bold)
      }
    }
  }
}
