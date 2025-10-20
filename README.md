# ESP32 物联网设备配网 App

一个专为物联网设备设计的 Android 配网应用，支持 ESP32 设备的快速配置和连接。

## ✨ 功能特性

- 🔍 **自动扫描设备** - 持续自动搜索附近的 ESP32 设备
- 📱 **简洁界面** - 面向终端用户的友好界面设计
- 🔒 **安全配置** - 敏感配置信息不暴露给用户
- ⚡ **快速配网** - 一键完成设备 Wi-Fi 和 MQTT 配置
- 🔄 **自动重连** - 配网完成后自动恢复原 Wi-Fi 连接

## 📋 系统要求

- Android 10 (API 29) 或更高版本
- 已开启定位服务（扫描 Wi-Fi 必需）
- 网络连接权限

## 🚀 使用方法

### 1. 扫描设备
- 打开应用后自动开始扫描
- 将手机靠近 ESP32 设备
- 等待设备出现在列表中

### 2. 选择设备
- 点击列表中的设备进行选择
- 选中的设备会高亮显示

### 3. 配置 Wi-Fi
- 输入您家中的 Wi-Fi 名称
- 输入 Wi-Fi 密码

### 4. 开始配网
- 点击"开始配网"按钮
- 等待配网完成
- 设备将自动连接到您的 Wi-Fi

## 🏗️ 技术栈

- **语言**: Kotlin
- **UI**: Jetpack Compose
- **架构**: MVVM (Compose 状态管理)
- **网络**: OkHttp
- **JSON**: Gson
- **协程**: Kotlin Coroutines

## 📦 项目结构

```
app/
├── src/
│   └── main/
│       ├── java/com/example/mqtt_test/
│       │   ├── MainActivity.kt       # 主 Activity
│       │   ├── Theme.kt              # 主题配置
│       │   └── ui/                   # UI 组件
│       ├── res/                      # 资源文件
│       └── AndroidManifest.xml       # 应用清单
├── build.gradle.kts                  # 应用构建配置
└── proguard-rules.pro                # ProGuard 规则
```

## 🔧 配置说明

### MQTT 配置
在 `MainActivity.kt` 中配置您的 MQTT 服务器信息：

```kotlin
companion object {
    private const val MQTT_HOST = "your-mqtt-server.com"
    private const val MQTT_PORT = 1883
    private const val MQTT_USERNAME = "your-username"
    private const val MQTT_PASSWORD = "your-password"
    
    private const val BACKEND_URL = "https://your-backend.com/claim/start"
}
```

### 设备识别
应用会自动扫描包含 `"WF-AUTO-"` 前缀的 Wi-Fi 热点作为 ESP32 设备。

## 🔐 权限说明

应用需要以下权限：

- `ACCESS_FINE_LOCATION` - 扫描 Wi-Fi 设备
- `ACCESS_COARSE_LOCATION` - 扫描 Wi-Fi 设备
- `CHANGE_WIFI_STATE` - 连接设备热点
- `ACCESS_WIFI_STATE` - 读取 Wi-Fi 状态
- `ACCESS_NETWORK_STATE` - 网络状态检查
- `CHANGE_NETWORK_STATE` - 网络切换
- `NEARBY_WIFI_DEVICES` - Android 13+ 扫描 Wi-Fi

## 📱 配网流程

1. **连接设备热点** - 自动连接到 ESP32 设备的热点
2. **获取设备信息** - 从设备获取 `device_id` 和 `claim_token`
3. **后端验证** - 调用后端接口获取 `session_token`
4. **配置设备** - 发送 Wi-Fi 和 MQTT 配置到设备
5. **设备重启** - 通知设备重启并连接到新 Wi-Fi
6. **恢复连接** - 自动断开设备热点，恢复原 Wi-Fi

## 🛠️ 开发说明

### 环境要求
- Android Studio Hedgehog | 2023.1.1 或更高
- JDK 11
- Gradle 8.0+

### 构建项目
```bash
./gradlew assembleDebug
```

### 安装到设备
```bash
./gradlew installDebug
```

## 📄 License

本项目采用 MIT 许可证 - 查看 [LICENSE](LICENSE) 文件了解详情

## 👥 贡献

欢迎提交 Issue 和 Pull Request！

## 📞 联系方式

如有问题或建议，请通过以下方式联系：
- 提交 Issue
- 发送邮件

---

**注意**: 这是一个物联网设备配网工具，请确保在合法合规的前提下使用。

