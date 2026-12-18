package com.studikitez.app.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.messaging.FirebaseMessaging
import com.studikitez.app.Graph
import com.studikitez.app.data.Batch
import com.studikitez.app.data.CallInvite
import com.studikitez.app.data.DesignCatalog
import com.studikitez.app.data.FreeScreen
import com.studikitez.app.data.NameEffect
import com.studikitez.app.data.NotificationItem
import com.studikitez.app.data.PendingCall
import com.studikitez.app.data.Policy
import com.studikitez.app.data.Session
import com.studikitez.app.data.ThemeSpec
import com.studikitez.app.data.UserProfile
import com.studikitez.app.security.SecurityAlert
import com.studikitez.app.security.SecurityGuard
import com.studikitez.app.ui.theme.ThemeCatalog
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

enum class Gate { LOADING, SIGNED_OUT, ONBOARDING, READY, SUSPENDED, BANNED, LOCKED }

data class Ui(
  val gate: Gate = Gate.LOADING,
  val session: Session = Session(),
  val profile: UserProfile? = null,
  val themeId: String = "ink",
  val design: DesignCatalog = DesignCatalog(),
  val screens: List<FreeScreen> = emptyList(),
  val notifications: List<NotificationItem> = emptyList(),
  val unread: Int = 0,
  val batches: List<Batch> = emptyList(),
  val loadingBatches: Boolean = false,
  val busy: Boolean = false,
  val error: String? = null,
  val toast: String? = null,
  val security: SecurityAlert? = null,
  val pendingCall: PendingCall? = null,
  val policy: Policy = Policy(),
  val trialUntil: Long = 0L,
  val trialUsed: Boolean = false,
  val trialAskDismissed: Boolean = false,
  val nameEffect: String = "none",
  val now: Long = System.currentTimeMillis(),
) {
  val theme: ThemeSpec get() = ThemeCatalog.resolve(themeId, design)
  val effects: List<NameEffect> get() = ThemeCatalog.effects(design)

  /** Trial access ends by itself when the clock passes trialUntil. */
  val trialActive: Boolean get() = trialUntil > now
  val trialDaysLeft: Int
    get() = if (!trialActive) 0
    else kotlin.math.ceil((trialUntil - now) / 86_400_000.0).toInt().coerceAtLeast(1)

  /** One switch for every Premium perk: server Premium, staff, or the local trial. */
  val hasPremiumAccess: Boolean get() = profile?.hasPremium == true || trialActive
  val isTrial: Boolean get() = trialActive && profile?.hasPremium != true
  val premiumSource: String
    get() = when {
      profile?.isStaff == true -> "Studio"
      profile?.hasPremium == true -> "Premium"
      trialActive -> "Free trial"
      else -> "Free"
    }

  /** Name effect that is safe to show right now. */
  val activeEffect: String
    get() = if (!hasPremiumAccess) "none" else
      listOf(nameEffect, profile?.profileEffect.orEmpty())
        .firstOrNull { it.isNotBlank() && it != "none" } ?: "none"
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
  private val api = Graph.api
  private val store = Graph.store
  private val auth = Graph.auth
  private val repo = Graph.repo
  private val context: Context = app.applicationContext

  private val _ui = MutableStateFlow(Ui())
  val ui: StateFlow<Ui> = _ui.asStateFlow()

  private var profileJob: Job? = null
  private var invitesJob: Job? = null
  private var subscribedBatches = setOf<String>()
  private var guard: SecurityGuard? = null
  private var latestInvites: List<CallInvite> = emptyList()
  private val handledCalls = mutableSetOf<String>()

  init {
    viewModelScope.launch {
      store.themeId.collect { id -> update { it.copy(themeId = id) } }
    }
    viewModelScope.launch {
      store.session.collect { s ->
        if (!s.signedIn && _ui.value.gate != Gate.LOADING && _ui.value.gate != Gate.SIGNED_OUT) {
          profileJob?.cancel()
          update { it.copy(gate = Gate.SIGNED_OUT, session = Session(), profile = null) }
        }
      }
    }
    viewModelScope.launch {
      store.trialUntil.collect { until -> update { it.copy(trialUntil = until, now = System.currentTimeMillis()) } }
    }
    viewModelScope.launch {
      store.trialUsed.collect { used -> update { it.copy(trialUsed = used) } }
    }
    viewModelScope.launch {
      store.trialAskDismissed.collect { seen -> update { it.copy(trialAskDismissed = seen) } }
    }
    viewModelScope.launch {
      store.nameEffect.collect { effect -> update { it.copy(nameEffect = effect) } }
    }
    viewModelScope.launch {
      var wasActive = _ui.value.trialActive
      while (true) {
        val now = System.currentTimeMillis()
        update { it.copy(now = now) }
        val active = _ui.value.trialActive
        if (wasActive && !active) update { it.copy(toast = "Your 7-day free trial has ended") }
        wasActive = active
        delay(20_000)
      }
    }
    viewModelScope.launch { refreshDesign() }
    viewModelScope.launch { refreshScreens() }
    viewModelScope.launch { bootstrap() }
    startSecurity()
  }

  private fun update(block: (Ui) -> Ui) { _ui.value = block(_ui.value) }

  // ---------------- bootstrap / profile ----------------

  private suspend fun bootstrap() {
    val session = store.current()
    if (!session.signedIn) {
      update { it.copy(gate = Gate.SIGNED_OUT) }
      return
    }
    update { it.copy(session = session, gate = Gate.LOADING) }
    auth.ensureFirebase(session)
    listenProfile(session)
    listenInvites(session.uid)
    registerPush(session)
    refreshNotifications()
  }

  private fun listenInvites(uid: String) {
    invitesJob?.cancel()
    invitesJob = viewModelScope.launch {
      repo.observeCallInvites(uid).collect { invites ->
        latestInvites = invites
        offerInviteIfIdle()
      }
    }
  }

  private fun offerInviteIfIdle() {
    if (_ui.value.gate != Gate.READY) return
    if (_ui.value.pendingCall != null) return
    val invite = latestInvites.firstOrNull { it.callId !in handledCalls } ?: return
    handledCalls.add(invite.callId)
    update {
      it.copy(pendingCall = PendingCall(invite.callId, invite.from, invite.fromName, invite.video, true))
    }
  }

  private fun listenProfile(session: Session) {
    profileJob?.cancel()
    profileJob = viewModelScope.launch {
      repo.observeProfile(session.uid).collect { profile -> applyProfile(session, profile) }
    }
  }

  private suspend fun applyProfile(session: Session, profile: UserProfile?) {
    val name = profile?.displayName?.takeIf { it.isNotBlank() && !it.startsWith("+91") } ?: session.name
    val merged = session.copy(
      name = name,
      email = profile?.email ?: session.email,
      mobile = profile?.mobile?.ifBlank { session.mobile } ?: session.mobile,
      photo = profile?.photo ?: session.photo,
    )
    if (merged != session) runCatching { store.saveSession(merged) }
    val gate = when {
      profile?.locked == true -> Gate.LOCKED
      profile?.banned == true -> Gate.BANNED
      profile?.suspended == true -> Gate.SUSPENDED
      repo.onboardingNeeded(profile, session.uid) -> Gate.ONBOARDING
      else -> Gate.READY
    }
    update { it.copy(session = merged, profile = profile, gate = gate) }
    if (profile != null && profile.batches.isNotEmpty()) subscribeBatches(profile.batches)
    if (gate == Gate.READY) offerInviteIfIdle()
  }

  private fun subscribeBatches(batches: List<String>) {
    val fresh = batches.toSet() - subscribedBatches
    if (fresh.isEmpty()) return
    subscribedBatches = subscribedBatches + fresh
    viewModelScope.launch {
      runCatching { FirebaseMessaging.getInstance().subscribeToTopic("all") }
      fresh.forEach { id ->
        runCatching { FirebaseMessaging.getInstance().subscribeToTopic("batch_" + id.replace(Regex("[^A-Za-z0-9_.~-]"), "_")) }
      }
    }
  }

  private fun registerPush(session: Session) {
    viewModelScope.launch {
      val token = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull() ?: return@launch
      store.setFcmToken(token)
      runCatching { api.registerDevice(token, session, store.deviceId()) }
      runCatching { FirebaseMessaging.getInstance().subscribeToTopic("all") }
    }
  }

  // ---------------- auth ----------------

  fun sendOtp(rawMobile: String, onDone: (Boolean) -> Unit = {}) {
    val mobile = normalize(rawMobile) ?: run {
      update { it.copy(error = "Enter a valid 10-digit Indian mobile number") }
      onDone(false)
      return
    }
    viewModelScope.launch {
      update { it.copy(busy = true, error = null) }
      val result = runCatching { api.sendOtp(mobile, store.deviceId()) }
      result.onSuccess { device ->
        if (!device.isNullOrBlank()) { /* device id is managed locally */ }
        update { it.copy(busy = false) }
        onDone(true)
      }.onFailure { err ->
        update { it.copy(busy = false, error = err.message ?: "Could not send the code") }
        onDone(false)
      }
    }
  }

  fun verifyOtp(rawMobile: String, otp: String, onDone: (Boolean) -> Unit = {}) {
    val mobile = normalize(rawMobile) ?: run {
      update { it.copy(error = "Enter a valid mobile number") }
      onDone(false)
      return
    }
    if (otp.trim().length < 4) {
      update { it.copy(error = "Enter the code you received") }
      onDone(false)
      return
    }
    viewModelScope.launch {
      update { it.copy(busy = true, error = null) }
      runCatching { auth.verifyOtp(mobile, otp.trim()) }
        .onSuccess { session ->
          update { it.copy(busy = false, session = session, gate = Gate.LOADING) }
          listenProfile(session)
          registerPush(session)
          refreshNotifications()
          onDone(true)
        }
        .onFailure { err ->
          update { it.copy(busy = false, error = err.message ?: "Verification failed") }
          onDone(false)
        }
    }
  }

  fun handleGoogle(uri: android.net.Uri, onDone: (Boolean) -> Unit = {}) {
    viewModelScope.launch {
      update { it.copy(busy = true, error = null) }
      runCatching { auth.completeGoogle(uri) }
        .onSuccess { session ->
          update { it.copy(busy = false, session = session, gate = Gate.LOADING) }
          listenProfile(session)
          registerPush(session)
          refreshNotifications()
          onDone(true)
        }
        .onFailure { err ->
          update { it.copy(busy = false, error = err.message ?: "Sign-in failed") }
          onDone(false)
        }
    }
  }

  fun signOut() {
    viewModelScope.launch {
      profileJob?.cancel()
      invitesJob?.cancel()
      latestInvites = emptyList()
      handledCalls.clear()
      _ui.value.pendingCall?.let { handledCalls.add(it.callId) }
      auth.signOut()
      subscribedBatches = emptySet()
      val cur = _ui.value
      update {
        Ui(
          gate = Gate.SIGNED_OUT,
          themeId = cur.themeId,
          design = cur.design,
          policy = cur.policy,
          trialUntil = cur.trialUntil,
          trialUsed = cur.trialUsed,
          trialAskDismissed = cur.trialAskDismissed,
          nameEffect = cur.nameEffect,
          now = System.currentTimeMillis(),
        )
      }
    }
  }

  fun saveOnboarding(name: String, mobile: String, batches: List<String>, goal: String, minutes: Int, onDone: (Boolean) -> Unit = {}) {
    val session = _ui.value.session
    if (!session.signedIn) { onDone(false); return }
    viewModelScope.launch {
      update { it.copy(busy = true, error = null) }
      runCatching { repo.saveOnboarding(session.uid, name, mobile, batches, goal, minutes) }
        .onSuccess {
          update { it.copy(busy = false, toast = "You are all set") }
          // The profile listener flips the gate to READY.
          onDone(true)
        }
        .onFailure { err ->
          update { it.copy(busy = false, error = err.message ?: "Could not save your setup") }
          onDone(false)
        }
    }
  }

  // ---------------- appearance ----------------

  fun setTheme(id: String) {
    val spec = ThemeCatalog.resolve(id, _ui.value.design)
    if (spec.premium && !_ui.value.hasPremiumAccess) {
      update { it.copy(toast = "This theme is a Premium feature") }
      return
    }
    viewModelScope.launch { store.setTheme(id) }
  }

  fun setNameEffect(effect: String) {
    val session = _ui.value.session
    val profile = _ui.value.profile
    if (!_ui.value.hasPremiumAccess && effect != "none") {
      update { it.copy(toast = "Name effects are a Premium feature") }
      return
    }
    viewModelScope.launch {
      // Save on this device first so the effect works even if the network is down.
      store.setNameEffect(effect)
      update { it.copy(nameEffect = effect) }
      if (!session.signedIn) {
        update { it.copy(toast = if (effect == "none") "Name effect turned off" else "Name effect applied") }
        return@launch
      }
      runCatching { repo.updateStyle(session.uid, effect, profile?.nameColor.orEmpty()) }
        .onSuccess { update { it.copy(toast = if (effect == "none") "Name effect turned off" else "Name effect applied") } }
        .onFailure { update { it.copy(toast = "Name effect applied on this device") } }
    }
  }

  fun changeIconPack(id: String) {
    if (id != "default" && !_ui.value.hasPremiumAccess) {
      update { it.copy(toast = "App icon packs are a Premium feature") }
      return
    }
    viewModelScope.launch {
      store.setIconPack(id)
      applyIcon(id)
      update { it.copy(toast = "App icon updated") }
    }
  }

  // ---------------- 7-day free trial ----------------

  fun startTrial() {
    if (_ui.value.hasPremiumAccess) {
      update { it.copy(toast = "Premium is already active") }
      return
    }
    if (_ui.value.trialUsed) {
      update { it.copy(toast = "The free trial was already used") }
      return
    }
    viewModelScope.launch {
      val until = store.startTrial(7)
      update {
        it.copy(
          trialUntil = until,
          trialUsed = true,
          trialAskDismissed = true,
          now = System.currentTimeMillis(),
          toast = "7-day free trial started. Enjoy Premium",
        )
      }
    }
  }

  fun dismissTrialAsk() {
    update { it.copy(trialAskDismissed = true) }
    viewModelScope.launch { store.dismissTrialAsk() }
  }

  private fun applyIcon(id: String) {
    val aliases = mapOf(
      "default" to "com.studikitez.app.MainActivityDefault",
      "gold" to "com.studikitez.app.MainActivityGold",
      "ice" to "com.studikitez.app.MainActivityIce",
      "rose" to "com.studikitez.app.MainActivityRose",
    )
    val pm = context.packageManager
    aliases.forEach { (key, cls) ->
      val state = if (key == id) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
      runCatching {
        pm.setComponentEnabledSetting(ComponentName(context.packageName, cls), state, PackageManager.DONT_KILL_APP)
      }
    }
  }

  // ---------------- remote content ----------------

  suspend fun refreshDesign() {
    val design = runCatching { api.design() }.getOrNull() ?: return
    update { it.copy(design = design, policy = design.policy) }
  }

  suspend fun refreshScreens() {
    val screens = runCatching { api.screens() }.getOrNull() ?: return
    update { it.copy(screens = screens) }
  }

  fun loadBatches(force: Boolean = false) {
    if (_ui.value.loadingBatches) return
    if (_ui.value.batches.isNotEmpty() && !force) return
    viewModelScope.launch {
      update { it.copy(loadingBatches = true) }
      val batches = runCatching { api.batches() }.getOrDefault(emptyList())
      update { it.copy(batches = batches, loadingBatches = false) }
    }
  }

  // ---------------- notifications ----------------

  fun refreshNotifications() {
    val session = _ui.value.session
    if (!session.signedIn) return
    viewModelScope.launch {
      val items = runCatching { api.notifications(session) }.getOrDefault(emptyList())
      update { it.copy(notifications = items, unread = items.count { n -> !n.read }) }
    }
  }

  fun markNotificationsRead(id: String? = null) {
    val session = _ui.value.session
    if (!session.signedIn) return
    viewModelScope.launch {
      runCatching { api.markNotificationsRead(session, id) }
      val items = _ui.value.notifications.map { if (id == null || it.id == id) it.copy(read = true) else it }
      update { it.copy(notifications = items, unread = items.count { n -> !n.read }) }
    }
  }

  fun toast(message: String) = update { it.copy(toast = message) }
  fun clearToast() = update { it.copy(toast = null) }
  fun clearError() = update { it.copy(error = null) }
  fun dismissSecurity() = update { it.copy(security = null) }

  fun refreshProfile() {
    val session = _ui.value.session
    if (!session.signedIn) return
    listenProfile(session)
  }

  // ---------------- security ----------------

  private fun startSecurity() {
    val g = SecurityGuard(context, api, store)
    guard = g
    g.startUsbMonitor(
      viewModelScope,
      graceSeconds = _ui.value.policy.usbGraceSeconds.coerceAtLeast(20),
      onWarning = { alert -> update { it.copy(security = alert) } },
      onClear = { update { it.copy(security = null) } },
      onStrike = { onStrike(it) },
    )
    g.startScreenshotWatcher(viewModelScope) { onStrike(it) }
  }

  private suspend fun onStrike(result: JSONObject) {
    val strikes = result.optInt("strikes", _ui.value.profile?.strikes ?: 0)
    val banned = result.optBoolean("banned", _ui.value.profile?.banned == true)
    val suspended = result.optBoolean("suspended", _ui.value.profile?.suspended == true)
    val reason = result.optString("reason").ifBlank { "Security policy violation" }
    update { ui ->
      ui.copy(
        security = SecurityAlert("$reason. Strike $strikes of ${result.optInt("maxStrikes", 3)}.", kind = "strike"),
        profile = ui.profile?.copy(strikes = strikes, banned = banned, suspended = suspended),
        gate = when {
          banned -> Gate.BANNED
          suspended -> Gate.SUSPENDED
          else -> ui.gate
        },
      )
    }
  }

  fun submitAppeal(message: String, onDone: (Boolean) -> Unit = {}) {
    val session = _ui.value.session
    if (!session.signedIn) { onDone(false); return }
    viewModelScope.launch {
      update { it.copy(busy = true, error = null) }
      runCatching { api.appeal(session, message) }
        .onSuccess {
          update { it.copy(busy = false, toast = "Appeal sent. The team will reply in Messages.", profile = it.profile?.copy(appealStatus = "pending")) }
          onDone(true)
        }
        .onFailure { err ->
          update { it.copy(busy = false, error = err.message ?: "Could not submit the appeal") }
          onDone(false)
        }
    }
  }

  // ---------------- calls ----------------

  fun setPendingCall(callId: String, video: Boolean, from: String, name: String) {
    if (callId.isBlank()) return
    update { it.copy(pendingCall = PendingCall(callId, from, name, video, true)) }
  }

  fun clearPendingCall() {
    _ui.value.pendingCall?.let { handledCalls.add(it.callId) }
    update { it.copy(pendingCall = null) }
  }

  override fun onCleared() {
    guard?.stop()
    super.onCleared()
  }

  private fun normalize(raw: String): String? {
    val digits = raw.filter { it.isDigit() }
    val ten = if (digits.length > 10) digits.takeLast(10) else digits
    return ten.takeIf { Regex("^[6-9]\\d{9}$").matches(it) }
  }

  private fun UserProfile?.hasPremiumAccessSafe(): Boolean = this?.hasPremium == true
}
