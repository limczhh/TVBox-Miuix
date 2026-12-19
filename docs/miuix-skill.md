# Miuix Skill 项目入口

本工作区内可触发的 Skill 位于：

- `.agent/skills/miuix-components/SKILL.md`：组件/API、依赖、官方文档和源代码证据。
- `.agent/skills/miuix-guidelines/SKILL.md`：页面结构、主题、颜色、状态、Insets、导航和可访问性。

新页面的执行顺序是：先用 `miuix-guidelines` 定义 Mobile 页面边界、分组间距与状态 owner，再用 `miuix-components` 核对具体组件 API 与参数，最后分别记录编译与运行验证结果。
