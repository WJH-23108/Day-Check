# 发布说明归档

每个版本的 Release 正文来源。发新版时：

```bash
GITHUB_TOKEN=ghp_xxx node scripts/new-release.mjs v3.3 release/daycheck-v3.3-release.apk release/notes/v3.3.md
```

正文格式取自 `CHANGELOG.md`：一句简介 + 几条人话改动。
