# TVBox Miuix

基于 [`q215613905/TVBoxOS`](https://github.com/q215613905/TVBoxOS) 进行移动端现代化改造的 Android 视频播放客户端，使用 Jetpack Compose 与 [Miuix](https://github.com/compose-miuix-ui/miuix) 重构移动端 UI。

> 本项目不内置任何视频源、直播源或第三方接口地址，仅提供客户端框架与播放能力。

## 主要功能

- **移动端原生交互壳**：基于 Compose + Miuix 的底部导航、二级页路由、壁纸实时模糊与深浅色主题适配。
- **首页与分类**：支持站源切换、推荐列表、分类页签、筛选条件与分页加载。
- **搜索**：支持关键词搜索、搜索历史、热搜词与站源筛选。
- **详情与播放**：支持线路切换、选集列表、排序、收藏、切源、手势控制（亮度/音量/进度/长按倍速）、弹幕与字幕浮层、投屏入口及全屏播放。
- **收藏与历史**：支持列表展示、多选/全选、批量删除及播放进度记录。
- **设置与数据管理**：支持点播/直播配置地址管理、扫码推送、播放器与解码设置、DNS、弹幕、壁纸、缓存清理及备份恢复。
- **直播入口**：当前仍通过原有 `LivePlayActivity` 提供直播播放能力，后续逐步迁移至 Compose。

## 界面截图

<!-- 公开前待补充实际应用截图 -->
| 首页 | 详情与播放 | 设置 |
| :---: | :---: | :---: |
| _截图占位（待补）_ | _截图占位（待补）_ | _截图占位（待补）_ |

## 使用前提

1. **Android 设备**：`java64` 构建要求 Android 7.0（API 24）及以上，且为 `arm64-v8a` 架构。
2. **自行准备配置源**：安装后在「设置」中填写合法的点播或直播配置地址（或通过局域网扫码推送）。
3. **仅限合规用途**：请勿用于访问未经授权的内容。

## 构建方法

### 环境要求

- JDK 21
- Android SDK（与 `app/build.gradle` 中的 `compileSdk 37.2` 匹配）

### 构建步骤

```powershell
.\gradlew assembleJava64Debug --no-daemon
```

> 若需构建 Release 版本，请自行配置签名密钥库，切勿将签名文件或密码提交到代码仓库。

## 目录结构

- `app/`：主 Android 应用模块（基于上游 `q215613905/TVBoxOS`，应用包名 `com.tvbox.next.leaf`）。
- `player/`、`quickjs/`、`pyramid/`：播放器与脚本运行时模块（`pyramid` 默认不启用）。
- `gradle/`、`build.gradle`、`settings.gradle`、`gradlew*`：Gradle 构建配置与包装器。
- `docs/`：迁移进度与开发规范文档。
- `.agent/`：本地开发辅助 Skill 规范。

## 致谢与上游关系

- 本项目基于开源项目 [`q215613905/TVBoxOS`](https://github.com/q215613905/TVBoxOS) 修改而来，保留其核心解析、播放与底层逻辑。
- 移动端 UI 组件库使用 [Miuix](https://github.com/compose-miuix-ui/miuix)。
- 感谢所有上游项目与开源库贡献者。

## 许可证

本项目遵循与上游 `TVBoxOS` 一致的 [GNU Affero General Public License v3.0 (AGPL-3.0)](LICENSE)。
