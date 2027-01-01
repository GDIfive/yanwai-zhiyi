# 言外之意 · 高情商回复手账

> 把对方发来的话贴进来，帮你把话说得刚刚好。纯离线，不联网、不上传聊天记录。

一个帮你「接话」的小工具：不知道回什么的时候，把对方发来的消息（或聊天截图）丢进来，它会告诉你这句话背后的潜台词，给 3 条不同侧重的候选回复，再附一份「下一步怎么办」的行动建议。

有网页版（单文件，双击就能用）和安卓 App（内置离线中文识字，能直接读聊天截图）。

<p>
  <img src="docs/screenshot-home.png" width="240" alt="首页">
  <img src="docs/screenshot-result.png" width="240" alt="候选回复与下一步建议">
  <img src="docs/screenshot-desktop.png" width="420" alt="桌面端">
</p>

## 功能

- **16 类恋爱聊天场景识别**：吐槽累 / 压力大、主动问候、邀约、想你夸你、试探关系、冷淡敷衍、吃醋不安、吵架指责、道歉和好、分享日常、划界限、求助借钱、报备、节日祝福、分开冷静、开玩笑……并给出「TA 这句话背后想要的是什么」
- **3 条候选回复**：先接住情绪 / 轻轻推进一点 / 留有余地，每条都能一键复制，还能展开看「为什么这么回」
- **5 种语气 × 3 种长度**：温柔体贴、俏皮撩一点、真诚直球、轻松幽默、克制留白；简短一句、适中自然、多说两句
- **4 个关系阶段**：刚认识 / 暧昧中 / 已在一起 / 有点摩擦，分寸感不一样
- **下一步怎么办**：局势判断、回复时机、3 步行动建议、先别做的事
- **聊天截图识字**：安卓端用 ML Kit 中文离线模型，长截图自动分块识别，按气泡左右分出「对方 / 我」，自动抓对方最后一句来分析
- **恋爱聊天小抄** 和 **本地历史记录**（只存在这台设备上）

## 快速开始

### 网页版

直接用浏览器打开 [`web/index.html`](web/index.html) 就行，单文件、零依赖、完全离线。

> 电脑上可以用 Chrome / Edge 的「文字识别」能力读截图；其他浏览器会提示用系统提取文字或交给 AI 读图。

### 安卓版

- 到 [Releases](../../releases) 下载最新的 APK 安装（Android 8.0+，约 23 MB，识字模型打包在安装包里）
- 或者自己构建：

```bash
cd android
./gradlew assembleDebug        # 调试包
./gradlew assembleRelease      # 发布包
```

发布包签名：把 `android/keystore.properties.example` 复制成 `android/keystore.properties`，填上你自己的签名信息（该文件和 `keystore/` 都已在 `.gitignore` 里，不会进仓库）。没有这个文件也能构建，打出来的是未签名包。

> 改了 `web/index.html` 之后，记得复制一份到 `android/app/src/main/assets/index.html` 再打包。

## 目录结构

```
.
├── web/
│   └── index.html              # 网页版（单文件：样式 + 话术库 + 逻辑都在这）
├── android/                    # 安卓工程（WebView 外壳）
│   ├── app/src/main/
│   │   ├── assets/index.html   # 和 web/index.html 同一份
│   │   ├── java/com/loomy/replyhelper/MainActivity.java
│   │   └── res/                # 图标、主题
│   ├── build.gradle
│   └── keystore.properties.example
├── docs/                       # 截图
├── LICENSE
└── README.md
```

## 技术栈

- 网页版：原生 HTML + CSS + JavaScript，无框架、无外部资源、无 CDN
- 安卓端：原生 WebView 外壳 + `JavascriptInterface` 桥接（剪贴板、选图、识字）+ `BitmapRegionDecoder` 长截图分块
- 识字：`com.google.mlkit:text-recognition-chinese`（模型随包内置，离线可用）
- 安卓工程：Gradle 9.5 / AGP 9.3 / JDK 17 / compileSdk 35 / minSdk 26

## 隐私

- 安卓端**没有申请联网权限**（Manifest 里把 ML Kit 自带的 INTERNET 等权限用 `tools:node="remove"` 移除了）
- 网页版不请求任何外部资源，话术库和逻辑都在页面里
- 聊天内容、历史记录只留在本机，不上传

## 更新记录

- **v1.3** 长截图分块识字（不再整张缩小，字不糊了）；自动抓对方最后一句；浏览器端长图同样分块
- **v1.2** 截图识字改走原生，不再经过 canvas 压缩；失败原因提示更具体
- **v1.1** 新图标；安卓端内置 ML Kit 中文识字；去掉联网权限
- **v1.0** 网页版：场景识别、候选回复、下一步建议、截图上传；安卓 WebView 版

## 免责声明

话术只是参考，真诚才是最好用的技巧。别拿它去骗人，也别因为一句「标准答案」丢了自己的语气。

## License

[MIT](LICENSE)
