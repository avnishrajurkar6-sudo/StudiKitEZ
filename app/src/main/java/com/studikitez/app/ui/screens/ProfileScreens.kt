package com.studikitez.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studikitez.app.data.NameEffect
import com.studikitez.app.data.ThemeSpec
import com.studikitez.app.ui.MainViewModel
import com.studikitez.app.ui.components.Avatar
import com.studikitez.app.ui.components.EmptyState
import com.studikitez.app.ui.components.GlassCard
import com.studikitez.app.ui.components.Pill
import com.studikitez.app.ui.components.SectionTitle
import com.studikitez.app.ui.components.enterFade
import com.studikitez.app.ui.components.relativeTime
import com.studikitez.app.ui.theme.EffectText
import com.studikitez.app.ui.theme.ThemeCatalog

@Composable
fun ProfileScreen(
  vm: MainViewModel,
  onAppearance: () -> Unit,
  onPremium: () -> Unit,
  onNotifications: () -> Unit,
) {
  val ui by vm.ui.collectAsStateWithLifecycle()
  val profile = ui.profile
  val context = LocalContext.current

  AuroraBackground {
    LazyColumn(
      Modifier.fillMaxSize(),
      contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(Modifier.enterFade(0), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text("You", style = MaterialTheme.typography.displayLarge, fontSize = 38.sp)
            Text("Your identity across app and website.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp)
          }
          if (ui.unread > 0) {
            Box(
              Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onNotifications),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Notifications, contentDescription = "Notifications", modifier = Modifier.size(20.dp))
            }
          }
        }
      }

      item {
        GlassCard(Modifier.fillMaxWidth().enterFade(50)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(
              name = profile?.displayName ?: ui.session.name,
              photo = profile?.photo ?: ui.session.photo,
              size = 62.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
              EffectText(
                text = profile?.displayName ?: ui.session.name.ifBlank { "Learner" },
                effectId = ui.activeEffect,
                design = ui.design,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 21.sp),
              )
              Text(
                profile?.email?.takeIf { it.isNotBlank() }
                  ?: profile?.mobile?.takeIf { it.isNotBlank() }?.let { "+91 $it" }
                  ?: ui.session.email.ifBlank { if (ui.session.mobile.isNotBlank()) "+91 ${ui.session.mobile}" else "" },
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(6.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (ui.isTrial) Pill("Trial · ${ui.trialDaysLeft}d left", filled = true)
                else if (ui.hasPremiumAccess) Pill("Premium", filled = true)
                if (profile?.isStaff == true) Pill("Studio")
                Pill("${profile?.strikes ?: 0}/3 strikes")
              }
            }
          }
          Spacer(Modifier.height(16.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("${profile?.xp ?: 0}", "XP", Modifier.weight(1f))
            Stat("${profile?.streak ?: 0}", "Streak", Modifier.weight(1f))
            Stat("${profile?.batches?.size ?: 0}", "Batches", Modifier.weight(1f))
          }
        }
      }

      item {
        GlassCard(Modifier.fillMaxWidth().enterFade(100), onClick = onAppearance) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
              Text("Theme studio", style = MaterialTheme.typography.titleMedium)
              Text("Themes, name effects and app icons", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
            Pill("Open", filled = true)
          }
          Spacer(Modifier.height(12.dp))
          Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeCatalog.themes(ui.design).take(13).forEach { theme ->
              ThemeSwatch(theme, selected = theme.id == ui.themeId) { vm.setTheme(theme.id) }
            }
          }
        }
      }

      item {
        GlassCard(Modifier.fillMaxWidth().enterFade(150), onClick = onPremium) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
              Text(
                when {
                  ui.isTrial -> "Free trial active"
                  ui.hasPremiumAccess -> "Premium active"
                  else -> "Premium"
                },
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                when {
                  ui.isTrial -> "${ui.trialDaysLeft} ${if (ui.trialDaysLeft == 1) "day" else "days"} left · all perks unlocked"
                  ui.hasPremiumAccess -> "All effects, themes, frames and badges unlocked"
                  ui.trialUsed -> "Your 7-day trial has ended"
                  else -> "7 days free trial? Name effects, themes, badges and icons"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp,
              )
            }
            Pill(
              when {
                ui.isTrial -> "${ui.trialDaysLeft}d"
                ui.hasPremiumAccess -> "Active"
                else -> "Explore"
              },
              filled = ui.hasPremiumAccess,
            )
          }
        }
      }

      item {
        GlassCard(
          Modifier.fillMaxWidth().enterFade(200), padding = 14.dp,
          onClick = { vm.toast("Open the Messages tab to reach the studio team") },
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text("Studio support", style = MaterialTheme.typography.titleMedium, fontSize = 14.sp, modifier = Modifier.weight(1f))
          }
        }
      }

      item {
        GlassCard(Modifier.fillMaxWidth().enterFade(250), padding = 14.dp, onClick = {
          runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/studikitesz")))
          }
        }) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Send, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
              Text("Telegram community", style = MaterialTheme.typography.titleMedium, fontSize = 14.sp)
              Text("Announcements and study groups", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.5.sp)
            }
          }
        }
      }

      item {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center) {
          TextButton(onClick = { vm.signOut() }) {
            Text("Sign out", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
          }
        }
      }

      item {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
          Text("StudiKitEZ · v${com.studikitez.app.data.ApiClient.VERSION}", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), fontSize = 10.sp)
          Text(
            "One account, synced with the website.",
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), fontSize = 9.5.sp,
          )
        }
      }
      item { Spacer(Modifier.height(20.dp)) }
    }
  }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
  Box(
    modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
      .padding(vertical = 10.dp, horizontal = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(value, fontWeight = FontWeight.Black, fontSize = 17.sp)
      Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.5.sp)
    }
  }
}

@Composable
fun ThemeSwatch(theme: ThemeSpec, selected: Boolean, onClick: () -> Unit) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
    Box(
      Modifier.size(42.dp).clip(CircleShape)
        .background(Color(theme.bg))
        .border(2.dp, Color(theme.accent), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(theme.accent), modifier = Modifier.size(17.dp))
    }
    Text(theme.name, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp), maxLines = 1)
  }
}

private data class BuiltInIcon(val id: String, val name: String, val note: String, val premium: Boolean = false)

@Composable
fun ThemeStudioScreen(vm: MainViewModel, onBack: () -> Unit, onPremium: () -> Unit) {
  val ui by vm.ui.collectAsStateWithLifecycle()
  val profile = ui.profile
  val premium = ui.hasPremiumAccess
  val themes = ThemeCatalog.themes(ui.design)
  val effects = ThemeCatalog.effects(ui.design)
  val icons = listOf(
    BuiltInIcon("default", "Ink", "Classic black"),
    BuiltInIcon("gold", "Gold", "Warm studio gold", premium = true),
    BuiltInIcon("ice", "Ice", "Cool glacier blue", premium = true),
    BuiltInIcon("rose", "Rose", "Soft rose quartz", premium = true),
  )

  Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
      Column(Modifier.weight(1f)) {
        Text("Theme studio", style = MaterialTheme.typography.titleLarge)
        Text("Make ${ui.theme.name} yours", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.5.sp)
      }
      if (!premium) Pill("Premium effects", onClick = onPremium)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
      Spacer(Modifier.height(8.dp))
      GlassCard(Modifier.fillMaxWidth().enterFade(0)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Avatar(name = profile?.displayName ?: ui.session.name, photo = profile?.photo ?: ui.session.photo, size = 46.dp)
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            EffectText(
              text = profile?.displayName ?: ui.session.name.ifBlank { "Your name" },
              effectId = ui.activeEffect,
              design = ui.design,
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              "This is how you appear in messages and community.",
              color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.5.sp,
            )
          }
          if (premium) Icon(Icons.Rounded.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
      }

      Spacer(Modifier.height(18.dp))
      SectionTitle("Themes", "${themes.size} available", null)
      Spacer(Modifier.height(10.dp))
      val columns = 3
      themes.chunked(columns).forEachIndexed { rowIndex, row ->
        Row(Modifier.fillMaxWidth().enterFade(rowIndex * 50), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          row.forEach { theme ->
            val on = theme.id == ui.themeId
            val locked = theme.premium && !premium
            GlassCard(
              Modifier.weight(1f),
              padding = 10.dp,
              onClick = { if (locked) onPremium() else vm.setTheme(theme.id) },
            ) {
              Box(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp))
                  .background(Color(theme.bg))
                  .border(1.5.dp, Color(theme.accent), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.BottomStart,
              ) {
                if (on) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(theme.accent), modifier = Modifier.padding(6.dp).size(16.dp))
                if (locked) {
                  Icon(
                    Icons.Rounded.Lock, contentDescription = "Premium theme",
                    tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(14.dp)
                      .clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).padding(2.dp),
                  )
                }
              }
              Text(
                theme.name, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                color = if (locked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 6.dp),
              )
            }
          }
          repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(10.dp))
      }

      Spacer(Modifier.height(8.dp))
      SectionTitle("Name effects", if (premium) "Tap to preview" else "Premium", if (!premium) onPremium else null)
      Spacer(Modifier.height(10.dp))
      effects.chunked(2).forEachIndexed { rowIndex, row ->
        Row(Modifier.fillMaxWidth().enterFade(rowIndex * 50), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          row.forEach { effect ->
            EffectTile(
              effect = effect,
              active = ui.activeEffect == effect.id,
              locked = !premium && effect.id != "none",
              design = ui.design,
              modifier = Modifier.weight(1f),
              onClick = { if (!premium && effect.id != "none") onPremium() else vm.setNameEffect(effect.id) },
            )
          }
          if (row.size == 1) Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
      }

      Spacer(Modifier.height(8.dp))
      SectionTitle("App icon", "Launcher", null)
      Spacer(Modifier.height(10.dp))
      icons.chunked(2).forEachIndexed { rowIndex, row ->
        Row(Modifier.fillMaxWidth().enterFade(rowIndex * 50), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          row.forEach { icon ->
            val locked = icon.premium && !premium
            GlassCard(
              Modifier.weight(1f), padding = 12.dp,
              onClick = { if (locked) onPremium() else vm.changeIconPack(icon.id) },
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Text("S", fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                  Text(icon.name, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                  Text(icon.note, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, maxLines = 1)
                }
                if (locked) Icon(Icons.Rounded.Lock, contentDescription = "Premium icon", modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
          if (row.size == 1) Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
      }

      Spacer(Modifier.height(8.dp))
      GlassCard(Modifier.fillMaxWidth().enterFade(120)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(Modifier.width(10.dp))
          Column(Modifier.weight(1f)) {
            Text("Saved automatically", style = MaterialTheme.typography.titleMedium, fontSize = 13.sp)
            Text(
              "Your theme and icon follow your account. The studio can add new themes from the website and they appear here.",
              color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.5.sp,
            )
          }
        }
      }
      Spacer(Modifier.height(30.dp))
    }
  }
}

@Composable
private fun EffectTile(
  effect: NameEffect,
  active: Boolean,
  locked: Boolean,
  design: com.studikitez.app.data.DesignCatalog?,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  GlassCard(modifier, padding = 12.dp, onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      EffectText(
        text = effect.name,
        effectId = effect.id,
        design = design,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
        modifier = Modifier.weight(1f),
      )
      if (locked) Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
      else if (active) Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
    }
    Text(
      when (effect.animation) {
        "pulse" -> "Glow pulse"
        "shimmer" -> "Soft shine"
        else -> "Classic"
      },
      color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.5.sp, modifier = Modifier.padding(top = 3.dp),
    )
  }
}

@Composable
fun PremiumScreen(vm: MainViewModel, onBack: () -> Unit, onOpenAppearance: () -> Unit) {
  val ui by vm.ui.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val premium = ui.hasPremiumAccess
  val perks = listOf(
    Triple("✨", "Animated name effects", "Shine, glow and colour names in messages, posts and your profile."),
    Triple("🎨", "Premium themes", "Extra looks made by the studio, in the Theme studio."),
    Triple("🖼️", "App icon packs", "Gold, Ice and Rose launcher icons."),
    Triple("🏅", "Premium badge", "A badge next to your name in community and leaderboards."),
  )
  val pulse = rememberInfiniteTransition(label = "premium-pulse")
  val glow by pulse.animateFloat(
    0.86f, 1.08f,
    infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
    label = "premium-glow",
  )
  val trialFraction = if (ui.trialActive) {
    ((ui.trialUntil - ui.now) / (7f * 86_400_000f)).coerceIn(0f, 1f)
  } else 0f

  Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
      Text("Premium", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
      Pill(
        when {
          ui.isTrial -> "Trial · ${ui.trialDaysLeft}d"
          premium -> "Active"
          ui.trialUsed -> "Trial ended"
          else -> "Free plan"
        },
        filled = premium,
      )
    }
    Column(
      Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(Modifier.height(14.dp))
      Box(
        Modifier.size(96.dp).clip(CircleShape)
          .background(MaterialTheme.colorScheme.primary)
          .enterFade(0),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          Icons.Rounded.AutoAwesome, contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(42.dp).graphicsLayer { scaleX = glow; scaleY = glow },
        )
      }
      Spacer(Modifier.height(18.dp))
      Text(
        when {
          ui.isTrial -> "Your free trial is on"
          premium -> "You're Premium"
          else -> "7 days free trial?"
        },
        modifier = Modifier.enterFade(70),
        style = MaterialTheme.typography.displayLarge, fontSize = 34.sp, textAlign = TextAlign.Center,
      )
      Text(
        when {
          ui.isTrial -> "Every Premium perk is unlocked for your trial."
          premium -> "Everything below is already active on your account."
          ui.trialUsed -> "Your free trial has ended. Get Premium on Telegram to unlock every perk again."
          else -> "Try every Premium perk free for 7 days. The trial starts now and ends by itself."
        },
        modifier = Modifier.enterFade(130).padding(top = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(20.dp))

      // Trial / status card
      GlassCard(Modifier.fillMaxWidth().enterFade(170)) {
        when {
          ui.isTrial -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(Modifier.weight(1f)) {
                Text("Free trial active", style = MaterialTheme.typography.titleMedium)
                Text(
                  "${ui.trialDaysLeft} ${if (ui.trialDaysLeft == 1) "day" else "days"} left",
                  color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                )
              }
              Pill("Ends by itself", filled = true)
            }
            Spacer(Modifier.height(12.dp))
            Box(
              Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surface)
            ) {
              Box(
                Modifier.fillMaxWidth(trialFraction.coerceAtLeast(0.04f)).height(8.dp)
                  .clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary)
              )
            }
            Text(
              "When the 7 days finish, Premium turns off automatically. Your study data stays the same.",
              color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp,
              modifier = Modifier.padding(top = 10.dp),
            )
            Spacer(Modifier.height(12.dp))
            Button(
              onClick = onOpenAppearance,
              modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(14.dp),
            ) { Text("Open Theme studio", fontWeight = FontWeight.Bold) }
          }
          premium -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(Modifier.width(10.dp))
              Column(Modifier.weight(1f)) {
                Text("Premium is active", style = MaterialTheme.typography.titleMedium)
                Text("Plan: ${ui.premiumSource}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
              }
            }
            Spacer(Modifier.height(12.dp))
            Button(
              onClick = onOpenAppearance,
              modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(14.dp),
            ) { Text("Use your perks in Theme studio", fontWeight = FontWeight.Bold) }
          }
          ui.trialUsed -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
              Spacer(Modifier.width(10.dp))
              Column(Modifier.weight(1f)) {
                Text("Free trial ended", style = MaterialTheme.typography.titleMedium)
                Text("The 7-day trial was already used on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
              }
            }
          }
          else -> {
            Text("Start your 7-day free trial", style = MaterialTheme.typography.titleMedium)
            Text(
              "No payment is needed. You get every perk now and the trial ends by itself after 7 days.",
              color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.5.sp,
              modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(14.dp))
            Button(
              onClick = { vm.startTrial() },
              modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp),
            ) { Text("Start 7-day free trial", fontWeight = FontWeight.Bold) }
          }
        }
      }
      Spacer(Modifier.height(22.dp))

      androidx.compose.material3.Text(
        "What you get", modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, fontSize = 17.sp,
      )
      Spacer(Modifier.height(10.dp))
      perks.forEachIndexed { index, (emoji, title, body) ->
        GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp).enterFade(200 + index * 55)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center,
            ) { Text(emoji, fontSize = 19.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
              Text(title, style = MaterialTheme.typography.titleMedium, fontSize = 14.sp)
              Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
            Icon(
              if (premium) Icons.Rounded.Check else Icons.Rounded.Lock,
              contentDescription = if (premium) "Unlocked" else "Locked",
              tint = if (premium) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(17.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(10.dp))
      Button(
        onClick = {
          runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/studikitesz"))) }
        },
        modifier = Modifier.enterFade(420).fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(18.dp),
      ) {
        Text(
          if (premium) "Open the studio channel" else "Get Premium on Telegram",
          fontWeight = FontWeight.Bold,
        )
      }
      Text(
        "Premium never changes your study data. It only changes how you look.",
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp),
      )
      Spacer(Modifier.height(30.dp))
    }
  }
}

@Composable
fun NotificationsScreen(vm: MainViewModel, onBack: () -> Unit) {
  val ui by vm.ui.collectAsStateWithLifecycle()

  Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
      Column(Modifier.weight(1f)) {
        Text("Notifications", style = MaterialTheme.typography.titleLarge)
        Text(
          if (ui.unread > 0) "${ui.unread} unread" else "You're all caught up",
          color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.5.sp,
        )
      }
      if (ui.unread > 0) {
        TextButton(onClick = { vm.markNotificationsRead() }) { Text("Mark all read") }
      }
    }

    if (ui.notifications.isEmpty()) {
      EmptyState("🔔", "Nothing yet", "New lessons, messages and studio announcements appear here even when the app is closed.")
    } else {
      LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        itemsIndexed(ui.notifications) { index, item ->
          GlassCard(
            Modifier.fillMaxWidth().enterFade(index * 35),
            padding = 14.dp,
            onClick = { vm.markNotificationsRead(item.id) },
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                Modifier.size(40.dp).clip(CircleShape).background(
                  if (item.superNotification) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                  else MaterialTheme.colorScheme.surfaceVariant
                ),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  when {
                    item.kind.contains("live") -> "🔴"
                    item.kind.contains("message") || item.kind.contains("dm") -> "💬"
                    item.kind.contains("community") || item.kind.contains("post") -> "🌱"
                    item.superNotification -> "📣"
                    else -> "🔔"
                  },
                  fontSize = 17.sp,
                )
              }
              Spacer(Modifier.width(12.dp))
              Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    item.title, style = MaterialTheme.typography.titleMedium, fontSize = 13.5.sp,
                    fontWeight = if (item.read) FontWeight.SemiBold else FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false),
                  )
                  if (!item.read) {
                    val t = rememberInfiniteTransition(label = "unread-${item.id}")
                    val alpha by t.animateFloat(
                      0.4f, 1f,
                      infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse),
                      label = "dot",
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = alpha)))
                  }
                }
                Text(
                  item.body, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.5.sp,
                  maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                Text(
                  relativeTime(item.at),
                  color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 9.5.sp,
                  modifier = Modifier.padding(top = 3.dp),
                )
              }
            }
          }
        }
        item { Spacer(Modifier.height(24.dp)) }
      }
    }
  }
}
