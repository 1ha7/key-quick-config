# key快捷配置

> 填一个 Key 就能聊天的安卓客户端。只走 OpenAI 兼容接口（`/v1/chat/completions`），官方 API、第三方中转站、自建网关、本地 Ollama 全部能接。

纯 Java、无 Gradle、无第三方依赖、全代码建 UI，安装包只有 60~80 KB。

## 特性

- **万能 Key**：地址 + Key + 模型三样填完就能聊，页面里可「测试连接」「拉取模型」避免瞎猜模型名
- **多账号**：每个账号一套独立配置、对话与用量，可设密码、切换、重命名、删除
- **换机不用重配**：迁移码 `KQC1:...`（零依赖）或 GitHub 私有 Gist 同步（可自动发现备份）
- **用量可见**：每条回复 `输入 12 · 输出 48 · 共 60 tokens`、本次对话累计、本机累计
- **额度查询**：三处「查额度」入口，试站点 `dashboard/billing/*`；站点没开放接口时用本机累计 token 兜底
- **Key 获取地址**：配置里可填站点链接，首页卡片一点即在 App 内打开，并自动填好你记录过的站点账号密码
- **流式输出**：SSE 逐段渲染；老中转站不认 `stream_options` 时自动去掉重试

## 下载安装

到 [Releases](https://github.com/1ha7/key-quick-config/releases) 按版本下载（Android 5.0+，覆盖安装不丢数据，包名固定 `com.jiaxiang.apihub`）。

| 版本 | 安装包 | 内容 |
| --- | --- | --- |
| v2.0 | `key快捷配置-v2.0.apk` | 首页「欢迎使用」、用户中心、多账号、迁移码与 Gist 同步（最新） |
| v1.3 | `key快捷配置-v1.3.apk` | 改名 key快捷配置、本机累计 token、App 内打开站点并自动填账号密码 |
| v1.2 | `万能Key-v1.2.apk` | 新增「Key 获取地址」 |
| v1.1 | `万能Key-v1.1.apk` | 每条回复 token 统计 + 查额度 |
| v1.0 | `万能Key-v1.0.apk` | 首个可用版：填地址 + Key + 模型即可聊天 |

## 三步上手

1. 装好打开 → 点「新建配置」
2. 填站点地址（如 `https://api.deepseek.com`，`/v1` 会自动补）、Key、模型（不确定就点「拉取模型」）
3. 保存 → 卡片上点「聊天」

地址怎么写都行，四种都能归一：根地址、`/v1`、带尾斜杠、完整 `/v1/chat/completions`。

## 你的数据在哪

- Key、配置、对话、用量全部存在**手机本机**的应用私有存储，不上传任何服务器
- 换机靠你自己控制的渠道：迁移码，或你自己的 GitHub 私有 Gist
- 迁移码里含你的 Key，**别发给别人**；GitHub token 只存本机，不写进迁移码和备份文件

## 自己打包

需要 JDK 17、Android build-tools 34、platform android-34，然后：

```bash
bash build.sh          # 产物 out/apihub.apk，最后打印 SIGN_OK
```

脚本会按 `JAVA_HOME` / `ANDROID_SDK_ROOT`（或 `ANDROID_HOME`）定位工具链；没有 keystore 时会现场生成一个（只适合本地调试，正式发布请用自己的 keystore：`KEYSTORE` / `KS_PASS` / `KS_ALIAS` 环境变量）。细节见 [docs/BUILD.md](docs/BUILD.md)。

## 目录结构

```
app/AndroidManifest.xml          清单（只有一个 INTERNET 权限）
app/res/values/strings.xml       应用名与文案
app/src/com/jiaxiang/apihub/
  MainActivity.java              首页：配置卡片、累计 token、Key 获取地址
  ConfigActivity.java            新建/编辑配置、测试连接、拉取模型
  ChatActivity.java              对话页：流式输出、token 统计
  AccountActivity.java           用户中心：账号、迁移码、Gist 同步
  WebPortalActivity.java         内置 WebView 打开站点并自动填账号密码
  ApiClient.java                 OpenAI 兼容请求、SSE、额度接口、地址归一化
  Store.java                    多账号存储（SharedPreferences）
  CloudSync.java                GitHub Gist 上传/下载/自动发现
  Ui.java                       纯代码建 UI 的小工具
build.sh                         打包脚本（aapt2 → javac → d8 → zipalign → apksigner）
make_icon.py                     生成启动图标
docs/                            使用说明与构建说明
```

## 已知限制

- 没有自建服务器，所以做不到「任意手机输入账号密码就同步」；要那样需要一台公网服务器，成本自负
- 额度查询只能试站点是否提供标准计费接口，很多中转站不提供，此时看本机累计 token
- 只支持 OpenAI 兼容协议，不支持 Anthropic/Gemini 原生协议

## 版本历史

见 [CHANGELOG.md](CHANGELOG.md)。

## 许可证

[MIT](LICENSE)。自用、改、分发都行，风险自负。
