/**
 * ESP32 物联网设备配网 App
 * 
 * 功能说明：
 * 1. 自动扫描并连接 ESP32 设备热点（名称包含 "WF-AUTO-"）
 * 2. 从设备获取 device_id 和 claim_token
 * 3. 调用后端接口获取 session_token
 * 4. 配置设备的 Wi-Fi 和 MQTT 参数
 * 5. 通知设备重启并完成配网
 * 
 * @author Created for IoT provisioning
 * @version 1.0
 */

package com.example.mqtt_test

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import com.example.mqtt_test.ui.theme.MQTT_testTheme
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.TimeUnit

// ==================== 数据模型 ====================

/**
 * 设备信息（从 ESP32 获取）
 * 
 * @property deviceId 设备唯一标识符
 * @property claimToken 设备认证令牌
 */
data class DeviceInfo(
    val deviceId: String,
    val claimToken: String
)

/**
 * 后端认证请求
 * 
 * @property deviceId 设备 ID
 * @property claimToken 设备认证令牌
 */
data class ClaimRequest(
    val deviceId: String,
    val claimToken: String
)

/**
 * 后端认证响应
 * 
 * @property sessionToken 会话令牌
 * @property expiresAt 过期时间
 */
data class ClaimResponse(
    val sessionToken: String,
    val expiresAt: String
)

/**
 * 设备配置请求
 * 
 * @property homeSsid 家庭 Wi-Fi 名称
 * @property homePass 家庭 Wi-Fi 密码
 * @property mqttHost MQTT 服务器地址
 * @property mqttPort MQTT 服务器端口
 * @property mqttUsername MQTT 用户名
 * @property mqttPassword MQTT 密码
 * @property sessionToken 会话令牌
 * @property userId 用户 ID（UUID）
 */
data class ProvisionRequest(
    val homeSsid: String,
    val homePass: String,
    val mqttHost: String,
    val mqttPort: Int,
    val mqttUsername: String,
    val mqttPassword: String,
    val sessionToken: String,
    val userId: String
)

/**
 * ESP32 设备信息（扫描结果）
 * 
 * @property ssid Wi-Fi 名称
 * @property bssid MAC 地址
 */
data class Esp32Device(
    val ssid: String,
    val bssid: String
)

// ==================== 主 Activity ====================

/**
 * 主 Activity - 负责权限请求和 UI 初始化
 */
class MainActivity : ComponentActivity() {
    
    // 权限请求回调
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (!allGranted) {
            Toast.makeText(this, "需要所有权限才能运行", Toast.LENGTH_LONG).show()
        }
    }
    
    companion object {
        // SharedPreferences 文件名
        const val PREFS_NAME = "mqtt_test_prefs"
        // 用户 ID 存储键
        const val KEY_USER_ID = "user_id"
        
        // MQTT 配置（内部配置，用户不可见）
        private const val MQTT_HOST = "nas.phenosolar.com"
        private const val MQTT_PORT = 1883
        private const val MQTT_USERNAME = "admin"
        private const val MQTT_PASSWORD = "123456"
        
        // 后端接口 URL（内部配置，用户不可见）
        private const val BACKEND_URL = "https://api.example.com/claim/start"
        
        // 内部访问方法
        internal fun getMqttHost() = MQTT_HOST
        internal fun getMqttPort() = MQTT_PORT
        internal fun getMqttUsername() = MQTT_USERNAME
        internal fun getMqttPassword() = MQTT_PASSWORD
        internal fun getBackendUrl() = BACKEND_URL
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 请求必要权限
        requestNecessaryPermissions()
        
        // 设置 Compose UI
        setContent {
            MQTT_testTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen()
                }
            }
        }
    }

    /**
     * 请求应用所需的所有权限
     * 包括：定位、Wi-Fi、网络访问等
     */
    private fun requestNecessaryPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,      // 精确定位（扫描 Wi-Fi 必需）
            Manifest.permission.ACCESS_COARSE_LOCATION,    // 粗略定位
            Manifest.permission.CHANGE_WIFI_STATE,         // 修改 Wi-Fi 状态
            Manifest.permission.ACCESS_WIFI_STATE,         // 访问 Wi-Fi 状态
            Manifest.permission.ACCESS_NETWORK_STATE,      // 访问网络状态
            Manifest.permission.CHANGE_NETWORK_STATE       // 修改网络状态
        )
        
        // Android 13+ 需要额外权限
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        
        // 过滤出未授予的权限
        val needRequest = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        
        // 请求权限
        if (needRequest.isNotEmpty()) {
            permissionLauncher.launch(needRequest.toTypedArray())
        }
    }
}

/**
 * 获取或生成用户 ID
 * 首次启动时生成 UUID 并保存，后续启动直接读取
 * 
 * @param context 上下文
 * @return 用户 ID（UUID 格式）
 */
fun getOrCreateUserId(context: Context): String {
    val prefs: SharedPreferences = context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
    var userId = prefs.getString(MainActivity.KEY_USER_ID, null)
    
    // 如果不存在，生成新的 UUID
    if (userId == null) {
        userId = UUID.randomUUID().toString()
        prefs.edit {
            putString(MainActivity.KEY_USER_ID, userId)
        }
    }
    
    return userId
}

// ==================== UI 主界面 ====================

/**
 * 主界面 Composable
 * 包含设备扫描、选择、配置和配网流程
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    // UI 状态变量
    var status by remember { mutableStateOf("待命中") }                    // 当前状态文本
    var isProcessing by remember { mutableStateOf(false) }                // 是否正在配网
    
    // 设备列表相关状态
    var esp32Devices by remember { mutableStateOf<List<Esp32Device>>(emptyList()) }  // 扫描到的设备列表
    var selectedDevice by remember { mutableStateOf<Esp32Device?>(null) }            // 当前选中的设备
    var isScanning by remember { mutableStateOf(false) }                             // 是否正在扫描
    var autoScanEnabled by remember { mutableStateOf(true) }                         // 是否开启自动扫描
    
    // 用户配置参数（Wi-Fi 信息）
    var homeWifiSsid by remember { mutableStateOf("") }          // 家庭 Wi-Fi SSID
    var homeWifiPassword by remember { mutableStateOf("") }      // 家庭 Wi-Fi 密码
    
    // 用户 ID（自动生成，内部使用）
    var userId by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        userId = getOrCreateUserId(context)
    }
    
    /**
     * 更新状态消息
     * @param message 状态内容
     */
    fun updateStatus(message: String) {
        status = message
    }
    
    // 自动扫描循环：页面进入后持续扫描，配网中暂停
    LaunchedEffect(autoScanEnabled, isProcessing) {
        while (autoScanEnabled && !isProcessing) {
            isScanning = true
            try {
                val devices = scanForEsp32Devices(context)
                esp32Devices = devices
                updateStatus(if (devices.isEmpty()) "持续自动搜索中..." else "发现 ${devices.size} 台设备")
            } catch (_: Exception) {
                // 忽略单次扫描失败
            } finally {
                isScanning = false
            }
            // 等待 4 秒再扫描
            delay(4000)
        }
    }
    
    /**
     * 主配网流程
     * 完整的设备配网流程：
     * 1. 连接到 ESP32 热点
     * 2. 获取设备信息
     * 3. 调用后端接口获取 session_token
     * 4. 配置设备 Wi-Fi 和 MQTT
     * 5. 通知设备重启
     * 6. 断开热点连接
     */
    fun startProvisioning() {
        // 检查是否选择了设备
        if (selectedDevice == null) {
            updateStatus("请先选择要配置的设备")
            return
        }
        
        // 检查 Wi-Fi 信息
        if (homeWifiSsid.isBlank()) {
            updateStatus("请输入 Wi-Fi 名称")
            return
        }
        
        scope.launch {
            isProcessing = true
            
            try {
                updateStatus("开始配网...")
                
                // 检查定位服务是否开启（扫描 Wi-Fi 必需）
                if (!isLocationEnabled(context)) {
                    updateStatus("请先开启定位服务")
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    return@launch
                }
                
                // 步骤 1: 连接到选中的 ESP32 热点
                updateStatus("正在连接设备...")
                val network = connectToSpecificEsp32Hotspot(context, selectedDevice!!) { msg ->
                    scope.launch(Dispatchers.Main) { updateStatus(msg) }
                }
                if (network == null) {
                    updateStatus("连接设备失败")
                    return@launch
                }
                
                updateStatus("设备已连接")
                delay(2000) // 等待连接稳定
                
                // 步骤 2: 从设备获取信息
                updateStatus("正在获取设备信息...")
                val deviceInfo = getDeviceInfo()
                if (deviceInfo == null) {
                    updateStatus("获取设备信息失败")
                    disconnectNetwork(context, network)
                    return@launch
                }
                
                // 步骤 3: 调用后端接口
                updateStatus("正在验证设备...")
                val claimResponse = callBackendClaimApi(MainActivity.getBackendUrl(), deviceInfo)
                if (claimResponse == null) {
                    updateStatus("设备验证失败")
                    disconnectNetwork(context, network)
                    return@launch
                }
                
                // 步骤 4: 向设备发送 Wi-Fi 配置
                updateStatus("正在配置设备...")
                val provisionSuccess = provisionDevice(
                    homeWifiSsid = homeWifiSsid,
                    homeWifiPassword = homeWifiPassword,
                    sessionToken = claimResponse.sessionToken,
                    userId = userId
                )
                
                if (!provisionSuccess) {
                    updateStatus("配置设备失败")
                    disconnectNetwork(context, network)
                    return@launch
                }
                
                // 步骤 5: 通知设备重启
                updateStatus("正在完成配置...")
                finalizeDevice()
                
                // 步骤 6: 断开设备热点
                delay(1000)
                disconnectNetwork(context, network)
                
                // 配网完成
                updateStatus("配网成功！")
                Toast.makeText(context, "设备配置成功，请等待设备上线", Toast.LENGTH_LONG).show()
                
            } catch (e: Exception) {
                updateStatus("配网失败: ${e.message}")
                e.printStackTrace()
            } finally {
                isProcessing = false
            }
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ESP32 物联网配网") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ESP32 设备选择区域
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("扫描附近设备", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = if (isScanning) "持续自动搜索中..." else "已就绪",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    if (esp32Devices.isEmpty()) {
                        Text(
                            text = "点击扫描按钮搜索 ESP32 设备",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(esp32Devices) { device ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedDevice = device
                                            updateStatus("已选择: ${device.ssid}")
                                        },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selectedDevice?.ssid == device.ssid)
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        else
                                            MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = device.ssid,
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                            Text(
                                                text = device.bssid,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (selectedDevice?.ssid == device.ssid) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "已选择",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            // Wi-Fi 配置区域
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Wi-Fi 配置", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "请输入您家中的 Wi-Fi 信息",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OutlinedTextField(
                        value = homeWifiSsid,
                        onValueChange = { homeWifiSsid = it },
                        label = { Text("Wi-Fi 名称") },
                        placeholder = { Text("请输入 Wi-Fi 名称") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isProcessing,
                        singleLine = true
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    OutlinedTextField(
                        value = homeWifiPassword,
                        onValueChange = { homeWifiPassword = it },
                        label = { Text("Wi-Fi 密码") },
                        placeholder = { Text("请输入 Wi-Fi 密码") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isProcessing,
                        singleLine = true
                    )
                }
            }
            
            // 状态显示
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isProcessing) 
                        MaterialTheme.colorScheme.tertiaryContainer 
                    else 
                        MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            }
            
            // 开始按钮
            Button(
                onClick = { startProvisioning() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = !isProcessing && selectedDevice != null && homeWifiSsid.isNotBlank()
            ) {
                Text(
                    text = if (isProcessing) "配网中..." else "开始配网",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

// ==================== 网络与 HTTP 工具函数 ====================

/**
 * HTTP 客户端（OkHttp）
 * 配置了 15 秒的超时时间
 */
private val httpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)  // 连接超时
    .readTimeout(15, TimeUnit.SECONDS)     // 读取超时
    .writeTimeout(15, TimeUnit.SECONDS)    // 写入超时
    .build()

/**
 * JSON 解析器（Gson）
 */
private val gson = Gson()

/**
 * 检查定位服务是否开启
 * @param context 上下文
 * @return true 如果定位服务已开启
 */
fun isLocationEnabled(context: Context): Boolean {
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
           locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
}

/**
 * 扫描附近的 ESP32 设备
 * 查找名称包含 "WF-AUTO-" 的 Wi-Fi 热点
 * 
 * @param context 上下文
 * @return ESP32 设备列表
 */
suspend fun scanForEsp32Devices(context: Context): List<Esp32Device> = withContext(Dispatchers.IO) {
    try {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        
        // 检查 Wi-Fi 是否开启
        if (!wifiManager.isWifiEnabled) {
            return@withContext emptyList()
        }
        
        // Android 10+ 需要定位权限才能读取扫描结果
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            return@withContext emptyList()
        }
        
        // 获取扫描结果
        val scanResults = wifiManager.scanResults
        val esp32Devices = mutableListOf<Esp32Device>()
        
        // 过滤出包含 "WF-AUTO-" 的设备
        scanResults.forEach { result ->
            // 根据 API 版本使用不同的方法获取 SSID
            val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.wifiSsid?.toString()?.removeSurrounding("\"") ?: ""
            } else {
                @Suppress("DEPRECATION")
                result.SSID ?: ""
            }
            
            @Suppress("DEPRECATION")
            val bssid = result.BSSID ?: ""
            
            if (ssid.contains("WF-AUTO-", ignoreCase = true)) {
                esp32Devices.add(Esp32Device(
                    ssid = ssid,
                    bssid = bssid
                ))
            }
        }
        
        // 去重（按 SSID）
        return@withContext esp32Devices.distinctBy { it.ssid }
        
    } catch (e: Exception) {
        e.printStackTrace()
        return@withContext emptyList()
    }
}

/**
 * 连接到指定的 ESP32 热点
 * 使用 WifiNetworkSpecifier 进行精确匹配连接
 * 
 * @param context 上下文
 * @param device 要连接的设备信息
 * @param onLog 日志回调函数
 * @return 网络对象，如果连接失败返回 null
 */
suspend fun connectToSpecificEsp32Hotspot(
    context: Context,
    device: Esp32Device,
    onLog: (String) -> Unit
): Network? = withContext(Dispatchers.IO) {
    try {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        
        // 确保 Wi-Fi 已开启
        if (!wifiManager.isWifiEnabled) {
            withContext(Dispatchers.Main) {
                onLog("⚠️ Wi-Fi 未开启，请手动开启")
            }
            return@withContext null
        }
        
        // 构建 Wi-Fi 网络请求（精确匹配 SSID 和 BSSID）
        val specifier = WifiNetworkSpecifier.Builder()
            .setSsid(device.ssid)
            .setBssid(android.net.MacAddress.fromString(device.bssid))
            .build()
        
        // 创建网络请求
        val networkRequest = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)  // 移除互联网能力，仅本地连接
            .setNetworkSpecifier(specifier)
            .build()
        
        var resultNetwork: Network? = null
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                resultNetwork = network
                // 将进程绑定到此网络
                connectivityManager.bindProcessToNetwork(network)
            }
            
            override fun onUnavailable() {
                resultNetwork = null
            }
        }
        
        // 请求网络连接
        connectivityManager.requestNetwork(networkRequest, networkCallback)
        
        // 等待连接（最多 30 秒）
        var waitTime = 0
        while (resultNetwork == null && waitTime < 30000) {
            delay(500)
            waitTime += 500
        }
        
        return@withContext resultNetwork
        
    } catch (e: Exception) {
        e.printStackTrace()
        withContext(Dispatchers.Main) {
            onLog("连接异常: ${e.message}")
        }
        return@withContext null
    }
}

/**
 * 断开网络连接
 * 解除进程与网络的绑定
 * 
 * @param context 上下文
 * @param network 要断开的网络（保留参数供将来扩展使用）
 */
@Suppress("UNUSED_PARAMETER")
fun disconnectNetwork(context: Context, network: Network) {
    try {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        connectivityManager.bindProcessToNetwork(null)
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

/**
 * 从 ESP32 设备获取设备信息
 * GET http://192.168.4.1/info
 * 
 * @return 设备信息（device_id 和 claim_token）
 */
suspend fun getDeviceInfo(): DeviceInfo? = withContext(Dispatchers.IO) {
    try {
        val request = Request.Builder()
            .url("http://192.168.4.1/info")
            .get()
            .build()
        
        val response = httpClient.newCall(request).execute()
        if (response.isSuccessful) {
            val body = response.body?.string()
            if (body != null) {
                // 解析 JSON 响应
                return@withContext gson.fromJson(body, DeviceInfo::class.java)
            }
        }
        return@withContext null
    } catch (e: Exception) {
        e.printStackTrace()
        return@withContext null
    }
}

/**
 * 调用后端认证接口
 * POST https://api.example.com/claim/start
 * 
 * @param backendUrl 后端接口 URL
 * @param deviceInfo 设备信息
 * @return 认证响应（包含 session_token）
 */
suspend fun callBackendClaimApi(backendUrl: String, deviceInfo: DeviceInfo): ClaimResponse? = withContext(Dispatchers.IO) {
    try {
        // 构建请求体
        val claimRequest = ClaimRequest(
            deviceId = deviceInfo.deviceId,
            claimToken = deviceInfo.claimToken
        )
        
        val jsonBody = gson.toJson(claimRequest)
        val requestBody = jsonBody.toRequestBody("application/json".toMediaType())
        
        // 发送 POST 请求
        val request = Request.Builder()
            .url(backendUrl)
            .post(requestBody)
            .build()
        
        val response = httpClient.newCall(request).execute()
        if (response.isSuccessful) {
            val body = response.body?.string()
            if (body != null) {
                // 解析 JSON 响应
                return@withContext gson.fromJson(body, ClaimResponse::class.java)
            }
        }
        return@withContext null
    } catch (e: Exception) {
        e.printStackTrace()
        return@withContext null
    }
}

/**
 * 向设备发送配置信息
 * POST http://192.168.4.1/provision
 * 配置内容包括：家庭 Wi-Fi、MQTT 服务器、用户 ID 等
 * 
 * @param homeWifiSsid 家庭 Wi-Fi SSID
 * @param homeWifiPassword 家庭 Wi-Fi 密码
 * @param sessionToken 会话令牌
 * @param userId 用户 ID（UUID）
 * @return true 如果配置成功
 */
suspend fun provisionDevice(
    homeWifiSsid: String,
    homeWifiPassword: String,
    sessionToken: String,
    userId: String
): Boolean = withContext(Dispatchers.IO) {
    try {
        // 构建配置请求
        val provisionRequest = ProvisionRequest(
            homeSsid = homeWifiSsid,
            homePass = homeWifiPassword,
            mqttHost = MainActivity.getMqttHost(),
            mqttPort = MainActivity.getMqttPort(),
            mqttUsername = MainActivity.getMqttUsername(),
            mqttPassword = MainActivity.getMqttPassword(),
            sessionToken = sessionToken,
            userId = userId
        )
        
        val jsonBody = gson.toJson(provisionRequest)
        val requestBody = jsonBody.toRequestBody("application/json".toMediaType())
        
        // 发送 POST 请求
        val request = Request.Builder()
            .url("http://192.168.4.1/provision")
            .post(requestBody)
            .build()
        
        val response = httpClient.newCall(request).execute()
        return@withContext response.isSuccessful
    } catch (e: Exception) {
        e.printStackTrace()
        return@withContext false
    }
}

/**
 * 通知设备重启
 * POST http://192.168.4.1/finalize
 * 设备收到此请求后会重启并连接到配置的 Wi-Fi
 * 
 * @return true 如果请求成功
 */
suspend fun finalizeDevice(): Boolean = withContext(Dispatchers.IO) {
    try {
        val request = Request.Builder()
            .url("http://192.168.4.1/finalize")
            .post("{}".toRequestBody("application/json".toMediaType()))
            .build()
        
        val response = httpClient.newCall(request).execute()
        return@withContext response.isSuccessful
    } catch (e: Exception) {
        e.printStackTrace()
        return@withContext false
    }
}

// 已移除 getCurrentTime，日志 UI 已删除，无需时间戳
