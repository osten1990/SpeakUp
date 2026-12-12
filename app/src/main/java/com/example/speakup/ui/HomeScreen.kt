package com.example.speakup.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.speakup.data.model.AppInfo
import com.example.speakup.data.model.AppSettings
import com.example.speakup.data.model.BluetoothDeviceData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isNotificationPermissionGranted by remember {
        mutableStateOf(viewModel.isNotificationServicePermissionGranted(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isNotificationPermissionGranted = viewModel.isNotificationServicePermissionGranted(context)
                viewModel.loadBluetoothDevices()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val settings by viewModel.settings.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val filteredApps by viewModel.filteredApps.collectAsState()
    val isLoadingApps by viewModel.isLoadingApps.collectAsState()
    val availableEngines by viewModel.availableEngines.collectAsState()
    val availableVoices by viewModel.availableVoices.collectAsState()
    val pairedBluetoothDevices by viewModel.pairedBluetoothDevices.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SpeakUp", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { viewModel.testTtsSpeech("Проверка работы речи SpeakUp!") }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Test Speech")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Permission Status Card
            PermissionCard(
                isPermissionGranted = isNotificationPermissionGranted,
                onGrantClick = {
                    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    context.startActivity(intent)
                }
            )

            // Tabs Header
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Приложения") },
                    icon = { Icon(Icons.Default.Apps, contentDescription = null) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Настройки") },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) }
                )
            }

            when (selectedTab) {
                0 -> AppsTabContent(
                    searchQuery = searchQuery,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    apps = filteredApps,
                    isLoading = isLoadingApps,
                    onToggleApp = viewModel::toggleAppSelection
                )
                1 -> SettingsTabContent(
                    settings = settings,
                    availableEngines = availableEngines,
                    availableVoices = availableVoices,
                    pairedBluetoothDevices = pairedBluetoothDevices,
                    onServiceEnabledChange = viewModel::setServiceEnabled,
                    onReadNotificationsChange = viewModel::setReadNotifications,
                    onReadCallerIdChange = viewModel::setReadCallerId,
                    onReadOnlyHeadphonesChange = viewModel::setReadOnlyHeadphones,
                    onAllowBluetoothHeadphonesChange = viewModel::setAllowBluetoothHeadphones,
                    onAllowWiredHeadphonesChange = viewModel::setAllowWiredHeadphones,
                    onReadOnlyScreenOffChange = viewModel::setReadOnlyScreenOff,
                    onReadSenderOnlyChange = viewModel::setReadSenderOnly,
                    onCleanTextChange = viewModel::setCleanTextEnabled,
                    onToggleBluetoothDevice = viewModel::toggleBluetoothDevice,
                    onTtsRateChange = viewModel::setTtsSpeechRate,
                    onTtsPitchChange = viewModel::setTtsPitch,
                    onSelectEngine = viewModel::setTtsEngine,
                    onSelectVoice = viewModel::setTtsVoice,
                    onTestSpeech = { viewModel.testTtsSpeech("Привет! Проверка работы синтеза речи.") }
                )
            }
        }
    }
}

@Composable
fun PermissionCard(
    isPermissionGranted: Boolean,
    onGrantClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPermissionGranted)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isPermissionGranted) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (isPermissionGranted)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isPermissionGranted)
                        "Доступ к уведомлениям получен"
                    else
                        "Требуется доступ к уведомлениям",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = if (isPermissionGranted)
                        "SpeakUp готов к зачитыванию сообщений"
                    else
                        "Нажмите для активации сервиса в настройках Android",
                    fontSize = 12.sp
                )
            }

            if (!isPermissionGranted) {
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = onGrantClick) {
                    Text("Включить")
                }
            }
        }
    }
}

@Composable
fun AppsTabContent(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    apps: List<AppInfo>,
    isLoading: Boolean,
    onToggleApp: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Поиск приложений...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true
        )

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(apps, key = { it.packageName }) { app ->
                    AppItemRow(app = app, onToggle = { onToggleApp(app.packageName) })
                }
            }
        }
    }
}

@Composable
fun AppItemRow(
    app: AppInfo,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val bitmap = remember(app.icon) { app.icon?.toBitmap() }
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Apps, contentDescription = null)
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.appName,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp
            )
            Text(
                text = app.packageName,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = app.isSelected,
            onCheckedChange = { onToggle() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTabContent(
    settings: AppSettings,
    availableEngines: List<TextToSpeech.EngineInfo>,
    availableVoices: List<Voice>,
    pairedBluetoothDevices: List<BluetoothDeviceData>,
    onServiceEnabledChange: (Boolean) -> Unit,
    onReadNotificationsChange: (Boolean) -> Unit,
    onReadCallerIdChange: (Boolean) -> Unit,
    onReadOnlyHeadphonesChange: (Boolean) -> Unit,
    onAllowBluetoothHeadphonesChange: (Boolean) -> Unit,
    onAllowWiredHeadphonesChange: (Boolean) -> Unit,
    onReadOnlyScreenOffChange: (Boolean) -> Unit,
    onReadSenderOnlyChange: (Boolean) -> Unit,
    onCleanTextChange: (Boolean) -> Unit,
    onToggleBluetoothDevice: (String) -> Unit,
    onTtsRateChange: (Float) -> Unit,
    onTtsPitchChange: (Float) -> Unit,
    onSelectEngine: (String?) -> Unit,
    onSelectVoice: (String?) -> Unit,
    onTestSpeech: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Основные тумблеры", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    SettingToggleRow(
                        title = "Включить SpeakUp",
                        subtitle = "Главный выключатель работы приложения",
                        icon = Icons.Default.Notifications,
                        checked = settings.isServiceEnabled,
                        onCheckedChange = onServiceEnabledChange
                    )

                    SettingToggleRow(
                        title = "Озвучивание уведомлений",
                        subtitle = "Зачитывать сообщения из выбранных мессенджеров",
                        icon = Icons.Default.Apps,
                        checked = settings.readNotifications,
                        onCheckedChange = onReadNotificationsChange
                    )

                    SettingToggleRow(
                        title = "Озвучивание звонящего",
                        subtitle = "Зачитывать кто звонит при входящем вызове",
                        icon = Icons.Default.PhoneInTalk,
                        checked = settings.readCallerId,
                        onCheckedChange = onReadCallerIdChange
                    )

                    SettingToggleRow(
                        title = "Только при выключенном экране",
                        subtitle = "Озвучивать сообщения только когда экран заблокирован/выключен",
                        icon = Icons.Default.ScreenLockPortrait,
                        checked = settings.readOnlyScreenOff,
                        onCheckedChange = onReadOnlyScreenOffChange
                    )

                    SettingToggleRow(
                        title = "Только в наушниках",
                        subtitle = "Озвучивать только при подключенной гарнитуре",
                        icon = Icons.Default.Headphones,
                        checked = settings.readOnlyHeadphones,
                        onCheckedChange = onReadOnlyHeadphonesChange
                    )

                    // Headphone Types & Bluetooth Device Selector if Headphones Mode is ON
                    if (settings.readOnlyHeadphones) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, top = 4.dp, bottom = 8.dp)
                        ) {
                            SettingToggleRow(
                                title = "Bluetooth-наушники",
                                subtitle = "Беспроводные гарнитуры",
                                icon = Icons.Default.Bluetooth,
                                checked = settings.allowBluetoothHeadphones,
                                onCheckedChange = onAllowBluetoothHeadphonesChange
                            )

                            if (settings.allowBluetoothHeadphones) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, top = 4.dp, bottom = 8.dp)
                                ) {
                                    Text(
                                        text = "Целевые Bluetooth-наушники:",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = if (settings.selectedBluetoothAddresses.isEmpty())
                                            "Выбраны все Bluetooth-устройства (отметьте конкретные при необходимости)"
                                        else
                                            "Работаем только с отмеченными наушниками ниже",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    if (pairedBluetoothDevices.isEmpty()) {
                                        Text(
                                            text = "Сопряженные Bluetooth-наушники не найдены.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            pairedBluetoothDevices.forEach { dev ->
                                                val isChecked = settings.selectedBluetoothAddresses.contains(dev.address)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable { onToggleBluetoothDevice(dev.address) }
                                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        Icons.Default.Headphones,
                                                        contentDescription = null,
                                                        tint = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Text(
                                                        text = dev.name,
                                                        modifier = Modifier.weight(1f),
                                                        fontSize = 13.sp,
                                                        fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                    Checkbox(
                                                        checked = isChecked,
                                                        onCheckedChange = { onToggleBluetoothDevice(dev.address) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            SettingToggleRow(
                                title = "Проводные наушники (3.5 мм / Type-C)",
                                subtitle = "Штекерные и Type-C гарнитуры",
                                icon = Icons.Default.Usb,
                                checked = settings.allowWiredHeadphones,
                                onCheckedChange = onAllowWiredHeadphonesChange
                            )
                        }
                    }

                    SettingToggleRow(
                        title = "Только имя отправителя",
                        subtitle = "Не зачитывать сам текст сообщения",
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        checked = settings.readSenderOnly,
                        onCheckedChange = onReadSenderOnlyChange
                    )

                    SettingToggleRow(
                        title = "Умное очищение текста",
                        subtitle = "Удалять эмодзи, ссылки и расшифровывать сокращения (спс, пж, руб)",
                        icon = Icons.Default.AutoAwesome,
                        checked = settings.cleanTextEnabled,
                        onCheckedChange = onCleanTextChange
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Системный TTS движок и голоса", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Engine Selection Dropdown
                    var engineExpanded by remember { mutableStateOf(false) }
                    val currentEngineLabel = availableEngines.firstOrNull { it.name == settings.selectedEnginePackage }?.label
                        ?: "По умолчанию (Системный)"

                    Text("Движок синтеза речи (TTS):", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    ExposedDropdownMenuBox(
                        expanded = engineExpanded,
                        onExpandedChange = { engineExpanded = !engineExpanded }
                    ) {
                        OutlinedTextField(
                            value = currentEngineLabel,
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = engineExpanded) },
                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = engineExpanded,
                            onDismissRequest = { engineExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("По умолчанию (Системный)") },
                                onClick = {
                                    onSelectEngine(null)
                                    engineExpanded = false
                                }
                            )
                            availableEngines.forEach { engine ->
                                DropdownMenuItem(
                                    text = { Text(engine.label) },
                                    onClick = {
                                        onSelectEngine(engine.name)
                                        engineExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Voice Selection Dropdown
                    var voiceExpanded by remember { mutableStateOf(false) }
                    val currentVoiceLabel = settings.selectedVoiceName ?: "Автоматический выбор голоса"

                    Text("Голос озвучки:", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    ExposedDropdownMenuBox(
                        expanded = voiceExpanded,
                        onExpandedChange = { voiceExpanded = !voiceExpanded }
                    ) {
                        OutlinedTextField(
                            value = currentVoiceLabel,
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = voiceExpanded) },
                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = voiceExpanded,
                            onDismissRequest = { voiceExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Автоматический выбор голоса") },
                                onClick = {
                                    onSelectVoice(null)
                                    voiceExpanded = false
                                }
                            )
                            availableVoices.take(30).forEach { voice ->
                                DropdownMenuItem(
                                    text = { Text("${voice.name} (${voice.locale.displayName})") },
                                    onClick = {
                                        onSelectVoice(voice.name)
                                        voiceExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Скорость речи: ${"%.1f".format(settings.ttsSpeechRate)}x")
                    Slider(
                        value = settings.ttsSpeechRate,
                        onValueChange = onTtsRateChange,
                        valueRange = 0.5f..2.0f,
                        steps = 15
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text("Высота тона: ${"%.1f".format(settings.ttsPitch)}")
                    Slider(
                        value = settings.ttsPitch,
                        onValueChange = onTtsPitchChange,
                        valueRange = 0.5f..1.5f,
                        steps = 10
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onTestSpeech,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.RecordVoiceOver, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Проверить озвучку")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("💡 Совет для Xiaomi, Huawei, Oppo, Vivo", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Чтобы система не закрывала SpeakUp в фоновом режиме, включите 'Автозапуск' и выберите 'Без ограничений' в настройках батареи для приложения.",
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Bottom Footer Version Label
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SpeakUp ver. 1.0 developed by Osten",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun Drawable.toBitmap(): Bitmap {
    if (this is BitmapDrawable && this.bitmap != null) {
        return this.bitmap
    }
    val bitmap = if (intrinsicWidth <= 0 || intrinsicHeight <= 0) {
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    } else {
        Bitmap.createBitmap(intrinsicWidth, intrinsicHeight, Bitmap.Config.ARGB_8888)
    }
    val canvas = Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bitmap
}
