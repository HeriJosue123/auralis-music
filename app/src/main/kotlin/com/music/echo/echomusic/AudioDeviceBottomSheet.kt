@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package echo.music.iad1tya.echomusic

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.music.echo.ui.screens.settings.ExtensionSettingsViewModel
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.PreferredAudioAddonIdKey
import echo.music.iad1tya.ui.component.LevelBar
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.roundToInt

data class AudioDevice(
  val name: String,
  val type: AudioDeviceType,
  val isConnected: Boolean,
  val isActive: Boolean = false,
  val batteryLevel: Int? = null,
  val deviceId: Int? = null,
)

enum class AudioDeviceType {
  BLUETOOTH,
  WIRED_HEADPHONES,
  PHONE_SPEAKER,
  EXTERNAL_SPEAKER,
  USB_HEADSET,
  HDMI,
  CHROMECAST,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AudioDeviceBottomSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  var audioDevices by remember { mutableStateOf<List<AudioDevice>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  val bottomSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

  val playerConnection = LocalPlayerConnection.current
  val service = playerConnection?.service

  val extensionSettingsViewModel: ExtensionSettingsViewModel = hiltViewModel()
  val availableAddons by extensionSettingsViewModel.addons.collectAsState()
  val (preferredAddonId, onPreferredAddonIdChange) =
    rememberPreference(key = PreferredAudioAddonIdKey, defaultValue = "")

  // Cast volume support
  val castHandler =
    remember(service) {
      try {
        service?.castConnectionHandler
      } catch (_: Exception) {
        null
      }
    }
  val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
  val castDeviceName by
    castHandler?.castDeviceName?.collectAsState() ?: remember { mutableStateOf(null) }
  val castVolume by
    castHandler?.castVolume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }

  // For Cast: use 0-100 range. For local: use system max.
  val effectiveMaxVolume =
    if (isCasting) 100 else audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

  var currentVolume by remember {
    mutableFloatStateOf(
      if (isCasting) castVolume * 100f
      else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat(),
    )
  }
  var isUserDragging by remember { mutableStateOf(false) }
  var maxVolume by remember { mutableStateOf(effectiveMaxVolume) }
  var lastCastVolumeSend by remember { mutableLongStateOf(0L) }

  // Sync maxVolume when casting state changes
  LaunchedEffect(isCasting) {
    maxVolume = effectiveMaxVolume
    if (!isUserDragging) {
      currentVolume =
        if (isCasting) castVolume * 100f
        else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
    }
  }

  // Sync Cast volume changes from remote
  LaunchedEffect(castVolume, isCasting) {
    if (isCasting && !isUserDragging) {
      currentVolume = castVolume * 100f
    }
  }

  val bluetoothLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
      if (isGranted) {
        loadDevices(
          context,
          service?.preferredDeviceId,
          onSuccess = { devices ->
            audioDevices = devices
            isLoading = false
          },
          onError = { error ->
            errorMessage = error
            isLoading = false
          },
        )
      } else {
        // Without the permission only the battery level is missing.
        loadDevices(
          context,
          service?.preferredDeviceId,
          onSuccess = { devices ->
            audioDevices = devices
            isLoading = false
          },
          onError = { error ->
            errorMessage = error
            isLoading = false
          },
        )
      }
    }

  fun refreshDevices() {
    loadDevices(
      context,
      service?.preferredDeviceId,
      onSuccess = { devices ->
        audioDevices = devices
        errorMessage = null
        isLoading = false
      },
      onError = { isLoading = false },
    )
  }

  // Keep a stable reference for BroadcastReceiver inside DisposableEffect
  val isCastingUpdated by rememberUpdatedState(isCasting)

  DisposableEffect(Unit) {
    val volumeChangeReceiver =
      object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
          if (intent.action == "android.media.VOLUME_CHANGED_ACTION") {
            val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
            if (streamType == AudioManager.STREAM_MUSIC && !isUserDragging && !isCastingUpdated) {
              currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
            }
          }
        }
      }

    val audioDeviceReceiver =
      object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
          refreshDevices()
        }
      }

    context.registerReceiver(
      volumeChangeReceiver,
      IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      context.registerReceiver(
        audioDeviceReceiver,
        IntentFilter().apply {
          addAction(AudioManager.ACTION_HEADSET_PLUG)
          addAction(AudioManager.ACTION_HDMI_AUDIO_PLUG)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
          }
        },
      )
    }

    if (checkBluetoothPermission(context)) {
      loadDevices(
        context,
        service?.preferredDeviceId,
        onSuccess = { devices ->
          audioDevices = devices
          isLoading = false
        },
        onError = { error ->
          errorMessage = error
          isLoading = false
        },
      )
    } else {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        bluetoothLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
      }
    }

    val handler = Handler(Looper.getMainLooper())

    val audioDeviceCallback =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        object : android.media.AudioDeviceCallback() {
          override fun onAudioDevicesAdded(
            addedDevices: Array<out android.media.AudioDeviceInfo>?,
          ) {
            refreshDevices()
          }

          override fun onAudioDevicesRemoved(
            removedDevices: Array<out android.media.AudioDeviceInfo>?,
          ) {
            refreshDevices()
          }
        }
      } else null

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioDeviceCallback != null) {
      audioManager.registerAudioDeviceCallback(audioDeviceCallback, handler)
    }

    val bluetoothReceiver =
      object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
          refreshDevices()
          handler.postDelayed({ refreshDevices() }, 1000)
          handler.postDelayed({ refreshDevices() }, 2500)
        }
      }

    context.registerReceiver(
      bluetoothReceiver,
      IntentFilter().apply {
        addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
        addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
      },
    )

    val batteryPollingRunnable =
      object : Runnable {
        override fun run() {
          refreshDevices()
          handler.postDelayed(this, 30000)
        }
      }
    handler.postDelayed(batteryPollingRunnable, 30000)

    onDispose {
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioDeviceCallback != null) {
          audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        }
        context.unregisterReceiver(volumeChangeReceiver)
        context.unregisterReceiver(audioDeviceReceiver)
        context.unregisterReceiver(bluetoothReceiver)
        handler.removeCallbacksAndMessages(null)
      } catch (e: IllegalArgumentException) {}
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = bottomSheetState,
    modifier = modifier,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 24.dp)
          .animateContentSize(),
    ) {
      val enabledAddons = availableAddons.filter { it.enabled }
      if (enabledAddons.isNotEmpty()) {
        ExtensionAudioSourceSelector(
          addons = enabledAddons,
          preferredAddonId = preferredAddonId,
          onPreferredAddonChange = onPreferredAddonIdChange,
        )
        Spacer(modifier = Modifier.height(24.dp))
      }

      EchoConnectQuickSwitcher(onDismiss = onDismiss)

      when {
        isLoading -> {
          Box(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(48.dp),
              strokeWidth = 3.dp,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        errorMessage != null -> {
          Column(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Outlined.Error,
              contentDescription = null,
              modifier = Modifier.size(48.dp),
              tint = MaterialTheme.colorScheme.error,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = errorMessage!!,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
              onClick = {
                isLoading = true
                refreshDevices()
              },
            ) {
              Text(text = stringResource(R.string.retry))
            }
          }
        }
        else -> {
          // Add Cast device as active when casting, keep all local devices
          val effectiveDevices =
            if (isCasting) {
              val castDevice =
                AudioDevice(
                  name = castDeviceName ?: stringResource(R.string.volume),
                  type = AudioDeviceType.CHROMECAST,
                  isConnected = true,
                  isActive = true,
                )
              listOf(castDevice) + audioDevices.map { it.copy(isActive = false) }
            } else {
              audioDevices
            }
          DeviceList(
            devices = effectiveDevices,
            onSelect = { device ->
              if (device.type != AudioDeviceType.CHROMECAST) {
                service?.setPreferredAudioDevice(device.deviceId)
                refreshDevices()
              }
            },
          )
        }
      }

      VolumeControlRow(
        label =
          if (isCasting) (castDeviceName ?: stringResource(R.string.volume))
          else stringResource(R.string.volume),
        volume = currentVolume,
        maxVolume = maxVolume,
        onVolumeChange = { newVolume ->
          currentVolume = newVolume
          if (isCasting) {
            // Throttled during a drag; the final value is sent when it ends.
            val now = SystemClock.elapsedRealtime()
            if (now - lastCastVolumeSend > 200L) {
              castHandler?.setVolume(newVolume / 100f)
              lastCastVolumeSend = now
            }
          } else {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVolume.roundToInt(), 0)
          }
        },
        onDragStart = { isUserDragging = true },
        onDragEnd = {
          isUserDragging = false
          if (isCasting) {
            castHandler?.setVolume(currentVolume / 100f)
            lastCastVolumeSend = SystemClock.elapsedRealtime()
          } else {
            currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
          }
        },
        modifier = Modifier.padding(top = 20.dp),
      )
    }
  }
}

private val AudioDeviceType.icon: ImageVector
  get() =
    when (this) {
      AudioDeviceType.BLUETOOTH -> Icons.Filled.Bluetooth
      AudioDeviceType.WIRED_HEADPHONES -> Icons.Filled.Headphones
      AudioDeviceType.USB_HEADSET -> Icons.Filled.Usb
      AudioDeviceType.HDMI -> Icons.Filled.Tv
      AudioDeviceType.EXTERNAL_SPEAKER -> Icons.Filled.Speaker
      AudioDeviceType.PHONE_SPEAKER -> Icons.Filled.PhoneAndroid
      AudioDeviceType.CHROMECAST -> Icons.Filled.Cast
    }

/** Every output in one list: the one playing is marked, a tap on another moves the music there. */
@Composable
internal fun DeviceList(devices: List<AudioDevice>, onSelect: (AudioDevice) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = stringResource(R.string.audio_devices),
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(bottom = 8.dp),
    )
    devices.forEach { device ->
      key(device.type, device.name) {
        Surface(
          selected = device.isActive,
          onClick = { if (!device.isActive) onSelect(device) },
          shape = RoundedCornerShape(18.dp),
          color =
            if (device.isActive) MaterialTheme.colorScheme.surfaceContainerHigh
            else androidx.compose.ui.graphics.Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
          ) {
            Icon(
              imageVector = device.type.icon,
              contentDescription = null,
              modifier = Modifier.size(24.dp),
            )
            Column(Modifier.weight(1f)) {
              Text(
                text = device.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (device.isActive) {
                Text(
                  text = stringResource(R.string.device_playing),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            device.batteryLevel?.let {
              Text(
                text = "$it%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (device.isActive) {
              Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun VolumeControlRow(
  label: String,
  volume: Float,
  maxVolume: Int,
  onVolumeChange: (Float) -> Unit,
  onDragStart: () -> Unit = {},
  onDragEnd: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val fraction = if (maxVolume > 0) (volume / maxVolume).coerceIn(0f, 1f) else 0f
  val percent = "${(fraction * 100).roundToInt()}%"
  Column(modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = percent,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Icon(
        imageVector = if (volume > 0f) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
        contentDescription = null,
        modifier = Modifier.size(24.dp),
      )
      LevelBar(
        fraction = fraction,
        onChange = { onVolumeChange(it * maxVolume) },
        onStart = onDragStart,
        onEnd = onDragEnd,
        label = label,
        valueText = percent,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

private fun loadDevices(
  context: Context,
  preferredDeviceId: Int?,
  onSuccess: (List<AudioDevice>) -> Unit,
  onError: (String) -> Unit,
) {
  try {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val devices = mutableListOf<AudioDevice>()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      val audioDevices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
      var hasActiveDevice = false

      audioDevices.forEach { deviceInfo ->
        val device =
          when (deviceInfo.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> {
              val batteryLevel =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                  try {
                    if (
                      ActivityCompat.checkSelfPermission(
                        context,
                        Manifest.permission.BLUETOOTH_CONNECT,
                      ) == PackageManager.PERMISSION_GRANTED
                    ) {
                      val bluetoothManager =
                        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                      val bluetoothAdapter = bluetoothManager.adapter
                      val pairedDevices = bluetoothAdapter?.bondedDevices
                      val btDevice = pairedDevices?.find {
                        it.name == deviceInfo.productName.toString()
                      }

                      @SuppressLint("MissingPermission")
                      val battery = btDevice?.let { device ->
                        try {
                          val method =
                            android.bluetooth.BluetoothDevice::class
                              .java
                              .getMethod("getBatteryLevel")
                          val level = method.invoke(device) as? Int
                          level
                        } catch (e: Exception) {
                          null
                        }
                      }
                      if (battery != null && battery >= 0 && battery <= 100) battery else null
                    } else null
                  } catch (e: Exception) {
                    null
                  }
                } else null

              AudioDevice(
                name = deviceInfo.productName?.toString() ?: "Dispositivo Bluetooth",
                type = AudioDeviceType.BLUETOOTH,
                isConnected = true,
                isActive = false,
                batteryLevel = batteryLevel,
                deviceId = deviceInfo.id,
              )
            }
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> {
              AudioDevice(
                name = context.getString(R.string.wired_headphones),
                type = AudioDeviceType.WIRED_HEADPHONES,
                isConnected = true,
                isActive = false,
                deviceId = deviceInfo.id,
              )
            }
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE -> {
              AudioDevice(
                name = deviceInfo.productName?.toString() ?: "Audio USB",
                type = AudioDeviceType.USB_HEADSET,
                isConnected = true,
                isActive = false,
                deviceId = deviceInfo.id,
              )
            }
            AudioDeviceInfo.TYPE_HDMI -> {
              AudioDevice(
                name = context.getString(R.string.hdmi),
                type = AudioDeviceType.HDMI,
                isConnected = true,
                isActive = false,
                deviceId = deviceInfo.id,
              )
            }
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> {
              AudioDevice(
                name = context.getString(R.string.phone_speaker),
                type = AudioDeviceType.PHONE_SPEAKER,
                isConnected = true,
                isActive = false,
                deviceId = deviceInfo.id,
              )
            }
            else -> null
          }
        device?.let { devices.add(it) }
      }

      val activeDevice = determineActiveDevice(audioManager, audioDevices, preferredDeviceId)
      val updatedDevices = devices.map { device ->
        device.copy(isActive = device.deviceId == activeDevice?.id)
      }

      val sortedDevices =
        updatedDevices.sortedWith(
          compareBy<AudioDevice> {
              when (it.type) {
                AudioDeviceType.PHONE_SPEAKER -> 0
                AudioDeviceType.WIRED_HEADPHONES -> 1
                AudioDeviceType.USB_HEADSET -> 2
                AudioDeviceType.BLUETOOTH -> 3
                else -> 4
              }
            }
            .thenBy { it.name },
        )

      onSuccess(sortedDevices.distinctBy { it.name })
    } else {
      loadDevicesLegacy(context, onSuccess, onError)
    }
  } catch (e: Exception) {
    onError("No se pudieron cargar los dispositivos: ${e.message}")
  }
}

private fun determineActiveDevice(
  audioManager: AudioManager,
  audioDevices: Array<AudioDeviceInfo>,
  preferredDeviceId: Int?,
): AudioDeviceInfo? =
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
    val preferred =
      if (preferredDeviceId != null) {
        audioDevices.find { it.id == preferredDeviceId }
      } else null

    preferred
      ?: when {
        audioDevices.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP } ->
          audioDevices.find { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
        audioDevices.any {
          it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        } ->
          audioDevices.find {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
              it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
          }
        else -> audioDevices.find { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
      }
  } else null

@Suppress("DEPRECATION")
private fun loadDevicesLegacy(
  context: Context,
  onSuccess: (List<AudioDevice>) -> Unit,
  onError: (String) -> Unit,
) {
  val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  val devices = mutableListOf<AudioDevice>()

  if (audioManager.isBluetoothA2dpOn) {
    devices.add(AudioDevice("Dispositivo Bluetooth", AudioDeviceType.BLUETOOTH, true, true))
  }
  if (audioManager.isWiredHeadsetOn) {
    devices.add(AudioDevice("Audífonos con cable", AudioDeviceType.WIRED_HEADPHONES, true, true))
  }
  if (audioManager.isSpeakerphoneOn) {
    devices.add(AudioDevice("Bocina externa", AudioDeviceType.EXTERNAL_SPEAKER, true, true))
  }
  if (devices.isEmpty() || !devices.any { it.isActive }) {
    devices.add(AudioDevice("Altavoz del teléfono", AudioDeviceType.PHONE_SPEAKER, true, true))
  }
  onSuccess(devices.filter { it.isActive }.take(1))
}

private fun checkBluetoothPermission(context: Context): Boolean =
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
      PackageManager.PERMISSION_GRANTED
  } else true

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExtensionAudioSourceSelector(
  addons: List<com.music.echo.extensions.AddonEndpoint>,
  preferredAddonId: String,
  onPreferredAddonChange: (String) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = "Fuente de audio",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.padding(bottom = 12.dp).fillMaxWidth(),
    )

    androidx.compose.foundation.layout.FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ToggleButton(
        checked = preferredAddonId.isBlank(),
        onCheckedChange = { if (it) onPreferredAddonChange("") },
        modifier = Modifier.height(44.dp).semantics { role = Role.RadioButton },
      ) {
        Text("Automático", style = MaterialTheme.typography.bodyMedium)
      }

      addons.forEach { addon ->
        ToggleButton(
          checked = preferredAddonId == addon.id,
          onCheckedChange = { if (it) onPreferredAddonChange(addon.id) },
          modifier = Modifier.height(44.dp).semantics { role = Role.RadioButton },
        ) {
          Text(
            text = addon.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun EchoConnectQuickSwitcher(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val lanManager =
    remember(context) { echo.music.iad1tya.lansync.LanSyncManager.getInstance(context) }
  val peers by lanManager.peers.collectAsState()
  val pairedPeerId by lanManager.pairedPeerId.collectAsState()
  val activeRemotePeer by lanManager.activeRemotePeer.collectAsState()
  val remoteStates by lanManager.remoteStates.collectAsState()

  val pairedPeer =
    remember(peers, pairedPeerId) {
      pairedPeerId?.let { pid -> peers.firstOrNull { it.id == pid } }
    } ?: return

  val isLive = activeRemotePeer?.id == pairedPeer.id
  val st = remoteStates[pairedPeer.id]

  Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
    Text(
      text = "Auralis Connect",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.padding(bottom = 10.dp),
    )
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      border =
        if (isLive) {
          androidx.compose.foundation.BorderStroke(
            1.5.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
          )
        } else null,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_echo_connect),
            contentDescription = null,
            tint =
              if (isLive) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = pairedPeer.name,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color =
                if (isLive) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            )
            val sub = st?.current?.let { "${it.title} — ${it.artist}" } ?: "Listo por Wi-Fi"
            Text(
              text = sub,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          androidx.compose.material3.FilledTonalButton(
            onClick = {
              if (isLive) lanManager.disconnectRemotePeer()
              else lanManager.handoffToPeer(pairedPeer)
              onDismiss()
            },
            modifier = Modifier.weight(1f),
          ) {
            Text(
              if (isLive) "Este teléfono" else "Reproducir en ${pairedPeer.name}",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          androidx.compose.material3.OutlinedButton(
            onClick = {
              lanManager.continueFromPeer(pairedPeer)
              onDismiss()
            },
            modifier = Modifier.weight(1f),
          ) {
            Text("Pasar al teléfono", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }
  }
}

@Composable
private fun EchoConnectLanSection(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val (lanSyncEnabled) =
    rememberPreference(echo.music.iad1tya.constants.LanSyncEnabledKey, defaultValue = false)
  if (!lanSyncEnabled) return

  val lanManager =
    remember(context) { echo.music.iad1tya.lansync.LanSyncManager.getInstance(context) }
  val peers by lanManager.peers.collectAsState()
  val remoteStates by lanManager.remoteStates.collectAsState()
  val statusMessage by lanManager.statusMessage.collectAsState()
  val activeRemotePeer by lanManager.activeRemotePeer.collectAsState()

  LaunchedEffect(peers) {
    while (true) {
      peers.forEach { peer -> lanManager.refreshPeerState(peer) }
      kotlinx.coroutines.delay(1500)
    }
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = "Auralis Connect",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.padding(bottom = 10.dp),
    )

    if (statusMessage != null) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        Text(
          text = statusMessage!!,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
      }
    }

    if (peers.isEmpty()) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Computer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = "Buscando una app de escritorio en tu Wi-Fi...",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        peers.forEach { peer ->
          val st = remoteStates[peer.id]
          val isLive = activeRemotePeer?.id == peer.id
          val peerIcon =
            if (peer.platform.equals("android", ignoreCase = true)) Icons.Filled.PhoneAndroid
            else Icons.Filled.Computer
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border =
              if (isLive) {
                androidx.compose.foundation.BorderStroke(
                  1.5.dp,
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                )
              } else null,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color =
                    if (isLive) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                  modifier = Modifier.size(40.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = peerIcon,
                      contentDescription = null,
                      tint =
                        if (isLive) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = peer.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color =
                      if (isLive) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val sub =
                    st?.current?.let { "${it.title} — ${it.artist}" }
                      ?: "${peer.platform.replaceFirstChar { c -> c.uppercase() }} • ${peer.host}"
                  Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                androidx.compose.material3.FilledTonalIconButton(
                  onClick = { lanManager.sendControl(peer, "toggle") },
                  modifier = Modifier.size(38.dp),
                ) {
                  Icon(
                    painter =
                      androidx.compose.ui.res.painterResource(
                        if (st?.playing == true) R.drawable.pause else R.drawable.play,
                      ),
                    contentDescription = "Reproducir/Pausar",
                    modifier = Modifier.size(18.dp),
                  )
                }
              }

              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
              ) {
                if (isLive) {
                  androidx.compose.material3.FilledTonalButton(
                    onClick = {
                      lanManager.disconnectRemotePeer()
                      onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                  ) {
                    Text("Desconectar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                } else {
                  androidx.compose.material3.FilledTonalButton(
                    onClick = {
                      lanManager.handoffToPeer(peer)
                      onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                  ) {
                    Text("Reproducir en ${peer.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                }
                androidx.compose.material3.OutlinedButton(
                  onClick = {
                    lanManager.continueFromPeer(peer)
                    onDismiss()
                  },
                  modifier = Modifier.weight(1f),
                ) {
                  Text("Pasar al teléfono", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }
    }
    Spacer(modifier = Modifier.height(16.dp))
  }
}
