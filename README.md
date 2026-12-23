# Joyride 项目版 · Android

基于 [fundotinc/joyride v0.1.27](https://github.com/fundotinc/joyride/tree/v0.1.27) 的**非官方实验分支**。本分支由独立维护者修改，与 OpenAI 和原项目维护团队没有隶属或背书关系。原作由 Thomas Dimson 和贡献者开发。

## 主要改动

- 按项目保存本地规则，支持导入 AGENTS.md 和导出单个项目的 JSON 备份。
- 导入、编辑和开关 Markdown 技能。只把启用的技能内容作为文本发送，不执行脚本。
- 预览后发送项目指令，可选择语音或仅文字任务。普通语音模式不附加项目。
- 本地会话上限可设为 1 至 1440 分钟，默认 15 分钟。服务端可以提前结束会话。

详见[使用说明](使用说明.md)及[变更记录](CHANGELOG.md)。

## 使用范围与隐私

无需登录即可管理本地项目。在线功能沿用上游的登录与通信实现，依赖外部服务，未确认对本分支的第三方接入授权。仅在拥有相应权限并符合适用条款时使用。请参阅 [OpenAI 使用条款](https://openai.com/policies/terms-of-use/) 和 [Skydive 产品介绍](https://openai.com/index/meet-skydive/)。本项目不提供服务资格，不绕过服务端限制。

授权后，应用可以读取当前界面并代为点击、滑动和输入。屏幕、确认的项目指令和语音模式下的麦克风音频会发送到外部服务。请检查导入的文本，避开敏感页面并保持在场。点 Stop 或停止屏幕共享可以结束会话。项目内容在同一 Android 用户下由本应用的登录账号共用，导出的 JSON 是明文。

## 构建与验证

支持 Android 13 及以上的 ARM64 和 ARMv7 设备。安装 JDK 21、Android SDK 37、Build Tools 36.0.0 和 Node.js 24，配置 JAVA_HOME、ANDROID_HOME 后运行以下命令。

```sh
./gradlew testDebugUnitTest assembleDebug
node --test tests/*.test.mjs
```

调试包输出到 `app/build/outputs/apk/debug/app-debug.apk`。本地测试覆盖项目管理、界面交互与模拟协议消息，尚未完成登录和在线真机联调。请使用自己的签名密钥构建发布版。仓库不包含签名私钥、用户登录数据或预编译 APK。

## 许可与来源

主体代码依照 [MIT 许可证](LICENSE) 发布。部分 nOS 引导界面采用 Apache-2.0，详见[第三方声明](THIRD_PARTY_NOTICES.md)。各品牌名称与图形权利归相应权利人所有。
