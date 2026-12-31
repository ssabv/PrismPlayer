# 版本更新说明

每次发版前，在 `release-notes/` 下新建与 Git 标签同名的 `.md` 文件，例如 `v0.15.119.md`，用简洁的条目写明本版更新内容：

```markdown
- 修复 xxx
- 优化 xxx
- 新增 xxx
```

推标签后，GitHub Actions 会自动把该文件放到 Release 说明的「更新内容」部分，App 更新弹窗也会读取并显示。建议控制在 4～6 条、800 字以内。
