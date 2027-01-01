# key快捷配置

> 填一个 Key 就能聊天的安卓客户端。只走 OpenAI 兼容接口（`/v1/chat/completions`），官方 API、第三方中转站、自建网关、本地 Ollama 全部能接。

纯 Java、无 Gradle、无第三方依赖、全代码建 UI，安装包只有 60~90 KB。

## 特性

- **万能 Key**：地址 + Key + 模型三样填完就能聊，页面里可「测试连接」「拉取模型」避免瞎猜模型名
- **外部导入**：每个聊天页都有「＋」，可以拍照、从相册选图、选 txt/md/json/csv/代码等文本文件一起发
- **输出文件**：长按回复可存成 txt / md / html / json / csv / py / java / js / sql / sh / bat / xml / apk / exe，或自定义扩展名，存完可直接分享
- **多账号**：每个账号一套独立配置、对话与用量，可设密码、切换、重命名、删除
- **换机不用重配**：迁移码 `KQC1:...`（零依赖）或 GitHub 私有 Gist 同步
- **用量可见**：每条回复 `输入 12 · 输出 48 · 共 60 tokens`、本次对话累计、本机累计
- **额度查询**：三处「查额度」入口，试站点 `dashboard/billing/*`；站点没开放接口时用本机累计 token 兜底
- **Key 获取地址**：配置里可填站点链接，首页卡片一点即在 App 内打开，并自动填好你记录过的站点账号密码
- **流式输出**：SSE 逐段渲染；老中转站不认 `stream_options` 时自动去掉重试

## 下载安装

Android 5.0+，包名固定 `com.jiaxiang.apihub`，覆盖安装不丢数据。完整列表见 [Releases](https://github.com/1ha7/key-quick-config/releases)。

| 版本 | 安装包（点击直下） | 内容 |
| --- | --- | --- |
| **v2.2（最新）** | [key-quick-config-2.2.apk](https://github.com/1ha7/key-quick-config/releases/download/v2.2/key-quick-config-2.2.apk) · 65 KB | 回复可存成任意格式文件；附件（拍照/图片/文本文件）导入 |
| v2.1 | [key-quick-config-2.1.apk](https://github.com/1ha7/key-quick-config/releases/download/v2.1/key-quick-config-2.1.apk) · 61 KB | 聊天页「＋」拍照 / 相册图片 / 文本文件导入 |
| v2.0 | [key-quick-config-2.0.apk](https://github.com/1ha7/key-quick-config/releases/download/v2.0/key-quick-config-2.0.apk) · 81 KB | 首页「欢迎使用」、用户中心、多账号、迁移码与 Gist 同步 |
| v1.3 | [key-quick-config-1.3.apk](https://github.com/1ha7/key-quick-config/releases/download/v1.3/key-quick-config-1.3.apk) · 69 KB | 改名 key快捷配置、本机累计 token、App 内打开站点并自动填账号密码 |
| v1.2 | [key-quick-config-1.2.apk](https://github.com/1ha7/key-quick-config/releases/download/v1.2/key-quick-config-1.2.apk) · 65 KB | 新增「Key 获取地址」 |
| v1.1 | [key-quick-config-1.1.apk](https://github.com/1ha7/key-quick-config/releases/download/v1.1/key-quick-config-1.1.apk) · 65 KB | 每条回复 token 统计 + 查额度 |
| v1.0 | [key-quick-config-1.0.apk](https://github.com/1ha7/key-quick-config/releases/download/v1.0/key-quick-config-1.0.apk) · 61 KB | 首个可用版：填地址 + Key + 模型即可聊天 |

> v1.0–v1.2 当时 App 名叫「万能Key」，v1.3 起改名「key快捷配置」；包名没变，可以逐版覆盖升级。

## 三步上手

1. 装好打开 → 点「新建配置」
2. 填站点地址（如 `https://api.deepseek.com`，`/v1` 会自动补）、Key、模型（不确定就点「拉取模型」）
3. 保存 → 卡片上点「聊天」

地址怎么写都行，四种都能归一：根地址、`/v1`、带尾斜杠、完整 `/v1/chat/completions`。

## 输入：图片与文件怎么发

聊天页输入框左边的「＋」：

- **拍照** → 调系统相机，存原图到应用私有目录，气泡里显示缩略图
- **从相册选图片** → 选一张，发送时长边缩到 1024px、JPEG 80 压缩成 `data:image/jpeg;base64,...` 直接进请求
- **选择文件** → txt / md / json / csv / log / 代码等文本类文件，内容当文本块发给模型（超过 40000 字截断）

一条消息最多带 5 个附件，发送前可在输入框上方逐个删除。图片只对支持视觉的模型有效（`gpt-4o`、`qwen-vl`、`glm-4v` 等）。

## 输出：把回复存成文件

长按任意一条模型回复：

- 复制全文
- 分享文本
- **保存为文件** → 选格式后可以改文件名，存到 `Android/data/com.jiaxiang.apihub/files/exports`，存完直接弹出分享按钮

格式覆盖：`txt` `md` `html` `json` `csv` `py` `java` `js` `sql` `sh` `bat` `xml` `apk` `exe`，以及自定义（文件名写什么后缀就存什么）。

要说清楚的一点：聊天接口返回的一定是**文本**。存成 `.apk` / `.exe` 这类格式时，只有内容是 base64 时 App 才会真解码成二进制（解码后如果是 `PK` 开头会告你）；否则存下来的是文本文件，能打开看、不能直接安装运行 —— App 会如实提示，不假装生成了可执行文件。真要可运行的程序，让它返回源码后自己编译（build.sh 就是个例子）。

## 你的数据在哪

- Key、配置、对话、用量全部存在**手机本机**的应用私有存储，不上传任何服务器
- 图片与文件存在应用私有目录 `filesDir/attach`，导出文件在 `exports`，聊天记录里只存路径
- 换机靠你自己控制的渠道：迁移码，或你自己的 GitHub 私有 Gist
- 迁移码里含你的 Key，**别发给别人**；GitHub token 只存本机，不写进迁移码和备份文件
- 站点账号密码以明文存在应用私有目录（别的 App 读不到，root 后可见）

## 自己打包

需要 JDK 17、Android build-tools 34、platform android-34，然后：

```bash
bash build.sh          # 产物 out/apihub.apk，最后打印 SIGN_OK
```

脚本会按 `JAVA_HOME` / `ANDROID_SDK_ROOT`（或 `ANDROID_HOME`）定位工具链；没有 keystore 时会现场生成一个（只适合本地调试，正式发布请用自己的 keystore：`KEYSTORE` / `KS_PASS` / `KS_ALIAS` 环境变量）。细节见 [docs/BUILD.md](docs/BUILD.md)。

## 目录结构

```
app/AndroidManifest.xml          清单（只有 INTERNET / ACCESS_NETWORK_STATE 权限）
app/res/values/strings.xml       应用名与文案
app/res/drawable/ic_launcher.xml 矢量启动图标（纯 XML，仓库不需位图）
app/src/com/jiaxiang/apihub/
  MainActivity.java              首页：配置卡片、累计 token、Key 获取地址
  ConfigActivity.java            新建/编辑配置、测试连接、拉取模型、查额度
  ChatActivity.java              对话页：流式输出、token 统计、附件导入、回复存文件
  AccountActivity.java           用户中心：账号、迁移码、Gist 同步
  WebPortalActivity.java         内置 WebView 打开站点并自动填账号密码
  Attach.java                    附件模型：图片压缩成 data URL、文本文件内联
  AttachProvider.java            零依赖 ContentProvider（相机临时文件 + 分享导出文件）
  Exporter.java                  把回复存成任意扩展名文件，base64 时解码为二进制
  ApiClient.java                 OpenAI 兼容请求、SSE、额度接口、地址归一化
  Store.java                     多账号存储（SharedPreferences）
  CloudSync.java                 GitHub Gist 上传/下载/自动发现
  Ui.java                        纯代码建 UI 的小工具
build.sh                         打包脚本（aapt2 → javac → d8 → zipalign → apksigner）
make_icon.py                     可选：用 Pillow 生成一套 PNG 图标
docs/                            使用说明与构建说明
scripts/legacy-apks.txt          版本归档清单（供发布工作流使用）
```

## 已知限制

- 没有自建服务器，所以做不到「任意手机输入账号密码就同步」；要那样需要一台公网服务器，成本自负
- 额度查询只能试站点是否提供标准计费接口，很多中转站不提供，此时看本机累计 token
- 只支持 OpenAI 兼容协议，不支持 Anthropic / Gemini 原生协议
- 附件只支持图片和文本类文件；PDF / 压缩包 / Office 文档需要先截图或转文本
- 输出的 `.apk` / `.exe` 只有在模型给出 base64 时才是真二进制；否则是文本文件
- 图片会消耗较多 token（一张 1024px JPEG 大约上千 token），不同站点计费不同
- v2.0 的「下载恢复」界面要求填 Gist ID（底层已支持留空自动发现，UI 校验下一版放开）

## 版本历史

见 [CHANGELOG.md](CHANGELOG.md)。

## 许可证

[MIT](LICENSE)。自用、改、分发都行，风险自负。
