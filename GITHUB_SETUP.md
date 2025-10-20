# GitHub 发布指南

## 📋 准备工作

你的项目已经准备好了！现在只需要创建 GitHub 仓库并推送代码。

## 🚀 发布步骤

### 方法 1: 使用 GitHub CLI (推荐)

1. **安装 GitHub CLI** (如果还没安装)
   - 访问: https://cli.github.com/
   - 下载并安装

2. **登录 GitHub**
   ```bash
   gh auth login
   ```

3. **创建并推送仓库**
   ```bash
   gh repo create esp32-provisioning-app --public --source=. --remote=origin --push
   ```

### 方法 2: 使用 GitHub 网页 (简单)

1. **创建新仓库**
   - 访问: https://github.com/new
   - 仓库名称: `esp32-provisioning-app` (或你喜欢的名字)
   - 描述: `ESP32 IoT Device Provisioning App - Android配网应用`
   - 选择 Public (公开) 或 Private (私有)
   - **不要**勾选 "Initialize this repository with a README"
   - 点击 "Create repository"

2. **推送代码**
   
   在项目目录下运行以下命令：
   
   ```bash
   # 添加远程仓库 (替换 YOUR_USERNAME 为你的 GitHub 用户名)
   git remote add origin https://github.com/YOUR_USERNAME/esp32-provisioning-app.git
   
   # 推送代码
   git branch -M main
   git push -u origin main
   ```

### 方法 3: 使用 SSH (如果你配置了 SSH 密钥)

```bash
git remote add origin git@github.com:YOUR_USERNAME/esp32-provisioning-app.git
git branch -M main
git push -u origin main
```

## 📝 后续操作

### 添加仓库主题标签
在 GitHub 仓库页面，点击 "Add topics" 添加：
- `android`
- `kotlin`
- `jetpack-compose`
- `esp32`
- `iot`
- `mqtt`
- `provisioning`

### 添加仓库描述
在仓库设置中添加描述：
```
一个专为物联网设备设计的 Android 配网应用，支持 ESP32 设备的快速配置和连接
```

### 启用 GitHub Pages (可选)
如果想添加在线文档：
1. 进入 Settings > Pages
2. Source 选择 "Deploy from a branch"
3. Branch 选择 `main` 和 `/docs` 文件夹

## 🎉 完成！

发布成功后，你的仓库地址会是：
```
https://github.com/YOUR_USERNAME/esp32-provisioning-app
```

## 📦 发布 Release

当准备发布正式版本时：

```bash
# 创建标签
git tag -a v1.0.0 -m "Version 1.0.0 - Initial Release"

# 推送标签
git push origin v1.0.0
```

然后在 GitHub 网页上：
1. 进入 Releases
2. 点击 "Draft a new release"
3. 选择刚才创建的标签
4. 添加发布说明
5. 上传 APK 文件（可选）

## 🔄 更新代码

以后修改代码后，使用以下命令推送：

```bash
git add .
git commit -m "描述你的修改"
git push
```

## ⚠️ 注意事项

1. **不要上传敏感信息**
   - 确保 `local.properties` 已被 `.gitignore` 忽略
   - 不要提交包含真实密钥的配置文件

2. **保护主分支** (可选)
   - 在 Settings > Branches 中设置分支保护规则
   - 要求 Pull Request 审核

3. **添加许可证**
   - 如果需要，添加 LICENSE 文件
   - 推荐使用 MIT 或 Apache 2.0

## 📞 需要帮助？

如果遇到问题，可以：
- 查看 GitHub 文档: https://docs.github.com/
- 提交 Issue 获取帮助

