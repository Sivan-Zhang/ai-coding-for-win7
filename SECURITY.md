# Security / 安全

## Reporting a vulnerability

Please do not publish security-sensitive details in a public issue. Contact the repository owner privately with a minimal reproduction and impact description.

## Safe deployment

- Keep `config.properties` local and out of Git.
- Use a dedicated, read-only database account whenever possible.
- Review generated diffs and database statements before approving them.
- Treat model output as untrusted until it has been reviewed.

## 安全建议

- 不要在公开 Issue 中披露安全漏洞细节；请私下联系仓库维护者。
- `config.properties` 必须仅保存在本机，不能提交到 Git。
- 数据库优先使用专用只读账号。
- 确认前请审阅 AI 生成的代码 Diff 和数据库语句。
- 模型输出在人工审阅前均应视为不可信内容。
