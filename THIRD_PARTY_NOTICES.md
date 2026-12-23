# 许可与变更说明

## Joyride

Copyright (c) 2026 Thomas Dimson and contributors

本分支基于 [Joyride v0.1.27](https://github.com/fundotinc/joyride/tree/v0.1.27)。原作者的 [MIT 许可证](LICENSE) 和[应用内副本](app/src/main/assets/licenses/joyride.txt) 均保留。相对于上游的主要改动包括本地时长、项目与文本技能管理、启动确认、指令回执处理和模拟测试。上游发布的安装包与本分支有区别。

## nOS setup artwork (decompOS)

Copyright 2026 Fun Limited Liability Company

原有引导界面源文件所附版权及 Apache-2.0 标识保留。完整条款与原有声明见 [nos-setup.txt](app/src/main/assets/licenses/nos-setup.txt)。本分支修改了 [SetupViews.kt](app/src/main/java/inc/fun/joyride/art/SetupViews.kt)，用于设置时长、显示倒计时和切换本地项目。

## 构建工具和外部依赖

Gradle Wrapper 保留上游脚本及 JAR 内的许可。AndroidX、QuickJS Kotlin、Kotlin Coroutines、WebRTC 等由 Gradle 解析，具体坐标见 [app/build.gradle.kts](app/build.gradle.kts)。分发编译产物前需要另行核对实际打包的依赖及其许可和声明要求。

本项目的开源许可不授予第三方商标、品牌素材或在线服务的使用权。OpenAI、ChatGPT 和 Skydive 等名称用于说明兼容目标，未获得官方背书。
