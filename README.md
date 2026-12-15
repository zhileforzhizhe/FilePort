# FilePort

通过网页在设备间传输文件的 Android 应用。手机上启动内嵌的 HTTP 文件服务器，
其他设备用浏览器打开链接即可浏览、下载文件；也可以在设置中开启网页上传，实现双向传输。

App 界面复刻 [KernelSU 管理器](https://github.com/tiann/KernelSU)（Miuix / 小米澎湃风格），
直接基于同一 [miuix](https://github.com/miuix-kmp/miuix) 组件库构建，
并复用了 KernelSU 的部分界面组件代码，视觉与交互和 KernelSU 保持一致。

## 功能

- **目录共享**：共享手机上的指定目录，或一键共享整个内部存储
- **网页访问**：其他设备浏览器打开链接即可浏览、下载文件，支持断点续传与视频进度拖动
- **网页上传**：可选开启，访问者可向手机上传文件，同名自动追加序号避免覆盖
- **链接分类**：自动识别并标注局域网 / 公网 / 运营商 NAT / 公网 IPv6 地址，
  使用 SIM 卡移动数据时可被外网直接访问
- **一键复制与二维码**：每条地址可一键复制完整链接（内含随机令牌防扫描），也可生成二维码分享
- **访问控制**：「允许公网访问」开关，关闭后仅同网络设备可访问
- **访问日志**：记录每一次下载与上传的时间、来源地址和文件
- **开机自启、主题切换**，界面跟随系统深浅色

## 下载

推送代码后由 GitHub Actions 自动构建 APK：

1. 打开仓库的 **Actions** 页面，选择最近一次 **Build** 运行
2. 在页面底部 **Artifacts** 区域下载 `FilePort-APK`
3. 也可以在 **Releases** 页面下载打好的标签版本

> Release 版使用 debug 签名，仅适合自行安装使用。

## 使用说明

1. 安装并打开 FilePort，首页点击状态卡启动服务
2. 首次使用会请求通知权限（用于前台服务常驻通知）
3. 切换到「共享」页，授予「所有文件访问」权限后添加要共享的目录
4. 回到首页，在「访问地址」卡片中复制链接（或点扫码图标），发给对方
5. 对方在浏览器打开链接即可浏览和下载文件
6. 需要对方传文件给你时，在「设置」中打开「允许网页上传」

同一 Wi-Fi 下使用局域网地址即可；出门在外使用移动数据时，
链接中的公网 IPv6 地址可被外网直接访问（个别运营商可能拦截入站端口）。

## 权限说明

| 权限 | 用途 |
|---|---|
| 所有文件访问 | 读取并共享你选择的目录，仅用于本机文件服务 |
| 通知 | 显示文件服务的前台常驻通知 |
| 网络 | 运行内嵌 HTTP 服务器与检测网络地址 |

链接自带 22 位随机令牌，未携带正确令牌的请求一律拒绝；
所有文件路径经过规范化校验，防止路径穿越。

## 构建

```bash
git clone https://github.com/zhileforzhizhe/FilePort.git
cd FilePort
./gradlew assembleRelease
```

需要 JDK 21 与 Android SDK（compileSdk 37.2）。

## 许可证

[GPL-3.0](./LICENSE)

本项目复用了 [KernelSU 管理器](https://github.com/tiann/KernelSU)（GPL-3.0）的界面组件代码，
因此整体按 GPL-3.0 授权发布。

## 致谢

- [KernelSU](https://github.com/tiann/KernelSU) —— 界面组件与设计风格来源（GPL-3.0）
- [miuix](https://github.com/miuix-kmp/miuix) —— Miuix / 小米风格 Compose 组件库（Apache-2.0）
- [Ktor](https://github.com/ktorio/ktor) —— 内嵌 HTTP 服务器
- [Jetpack Compose](https://developer.android.com/compose) —— UI 框架
