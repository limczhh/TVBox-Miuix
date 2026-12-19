# 文档总览

本项目（**TVBox Miuix**）已由“从零重写 `TVBox-Next`”切换为 **在 `q215613905/TVBoxOS` 上渐进式迁移至 Compose + Miuix**。原旧代码已移除，当前工程已直接位于仓库根目录。

## 当前文档

- [`miuix-skill.md`](miuix-skill.md)：Miuix 本地 Skill 触发与使用规范（位于 `.agent/skills/miuix-*`）。

## 工程与工具链状态

- **应用包名**：`com.tvbox.next.leaf`
- **构建环境**：Gradle + AGP + Kotlin + `compileSdk 37.2` + `minSdk 24`（`java64`）
- **UI 框架**：Compose + Miuix（`0.9.5-rc06`）
- **验证命令**（在仓库根目录执行）：
  ```powershell
  .\gradlew assembleJava64Debug --no-daemon
  ```
