# AI Coding for Win7

[![Java 8](https://img.shields.io/badge/Java-8-orange?logo=openjdk)](https://adoptium.net/)
[![Platform](https://img.shields.io/badge/platform-Windows%207%20x64%2B-0078D4?logo=windows)](https://github.com/Sivan-Zhang/ai-coding-for-win7)
[![GitHub stars](https://img.shields.io/github/stars/Sivan-Zhang/ai-coding-for-win7?style=flat)](https://github.com/Sivan-Zhang/ai-coding-for-win7/stargazers)

**A local-first AI coding and database workspace for Windows 7 x64 and newer.**

[English](#english) · [中文](#中文)

Latest source update: desktop **1.8.1** and optional Web server **0.3.2**. See [Web server setup](web-server/README.md). The Web server requires Node.js 24 or newer and is separate from the Java 8 desktop application; it does not support running its server runtime on Windows 7.

最新源码：桌面版 **1.8.1**，另附独立 Web 服务器版 **0.3.2**。部署方法见 [Web 版说明](web-server/README.md)。Web 服务端需要 Node.js 24+，与 Java 8 桌面端独立；其服务端运行时不支持 Windows 7。

---

<a id="english"></a>
## English

AI Coding for Win7 is a Java 8 desktop workspace for collaborating with OpenAI-compatible models on local codebases and databases. It keeps the developer in control: every code change is previewed as a diff before writing, and database writes require explicit confirmation.

### Highlights

- **Local project workflow** — scan, search, inspect, and edit a selected project without requiring an IDE plugin.
- **Agent loop** — the agent can inspect project context through controlled tools, show streamed output, and retain a clear tool trace.
- **Review before write** — preview line-level diffs, back up files automatically, and preserve common Windows encodings.
- **Database workspace** — browse schemas, run validated read-only SQL, preview results, and export CSV or Markdown.
- **Guardrails** — database writes and DDL are shown for approval; risky operations require an additional confirmation step.
- **Windows 7 support** — Java 8 and Swing keep the runtime lightweight and compatible with Windows 7 x64.

### Quick start

**Requirements:** JDK 8, Maven 3.8+, and an OpenAI-compatible model endpoint.

```bat
copy config.example.properties config.properties
mvn clean package
run.bat
```

Set your endpoint, model name, and API key in `config.properties`. The file is ignored by Git.

`run.bat` reports missing Java or build output instead of failing silently. Runtime data stays on your machine in `%USERPROFILE%\\.ai-coding-for-win7\\`.

### Windows portable EXE

Each GitHub Release can include a self-contained Windows 7 x64 portable EXE. It bundles a Java 8 runtime, so end users do not need a separate Java installation.

To build one locally, supply a redistributable Java 8 runtime in `jre8\\` and the packaging prerequisites described in [`packaging/README.md`](packaging/README.md), then run:

```bat
package-dist.bat
powershell -ExecutionPolicy Bypass -File packaging\\build-native-portable-exe.ps1 -Version 1.8.1
```

### Contributing

Issues and pull requests are welcome. Please include a clear reproduction case for bugs and run `mvn test` before opening a pull request. See [CONTRIBUTING.md](CONTRIBUTING.md).

### Security and privacy

The repository excludes API keys, database credentials, conversation data, logs, customer-specific assets, bundled JREs, JDBC drivers, and release binaries. Use a read-only database account whenever possible. See [SECURITY.md](SECURITY.md).

---

<a id="中文"></a>
## 中文

AI Coding for Win7 是一个基于 Java 8 的本地桌面 AI 工作台，面向本地代码项目与数据库协作。它始终保留人工控制：代码修改会先展示 Diff，数据库写入和 DDL 必须明确确认后才会执行。

### 主要能力

- **本地项目协作**：扫描、搜索、读取和编辑用户选择的项目，不依赖 IDE 插件。
- **多轮 Agent**：通过受控工具逐步获取项目上下文，实时展示模型输出与工具轨迹。
- **修改可审阅**：行级 Diff、自动备份，以及 UTF-8、UTF-8 BOM、GBK 等常见编码保护。
- **数据库工作台**：浏览数据库对象、校验只读 SQL、预览结果，并导出 CSV 或 Markdown。
- **安全控制**：数据库写入和 DDL 会先展示方案；高风险操作还需要额外确认。
- **Win7 兼容**：采用 Java 8 + Swing，兼容 Windows 7 x64 及更高版本。

### 快速开始

需要：JDK 8、Maven 3.8+，以及兼容 OpenAI 接口的模型服务。

```bat
copy config.example.properties config.properties
mvn clean package
run.bat
```

在 `config.properties` 填写自己的接口地址、模型名称和 API Key；该文件已被 Git 忽略。`run.bat` 会明确提示缺失的 Java 或构建文件。运行数据仅保存在本机 `%USERPROFILE%\\.ai-coding-for-win7\\`。

### Windows 便携 EXE

GitHub Release 可以提供内置 Java 8 的 Win7 x64 单文件便携 EXE，终端用户无需额外安装 Java。

本地构建时，请自行准备可再分发的 Java 8 运行时到 `jre8\\`，并按照 [`packaging/README.md`](packaging/README.md) 准备构建工具，然后执行：

```bat
package-dist.bat
powershell -ExecutionPolicy Bypass -File packaging\\build-native-portable-exe.ps1 -Version 1.8.1
```

### 参与贡献

欢迎提交 Issue 和 Pull Request。提交前请运行 `mvn test`，并为 Bug 提供可复现步骤。详见 [CONTRIBUTING.md](CONTRIBUTING.md)。

### 安全与隐私

仓库不会包含 API Key、数据库账号密码、对话记录、日志、客户品牌资源、内置 JRE、JDBC 驱动或发布二进制。建议数据库连接始终使用只读账号。详见 [SECURITY.md](SECURITY.md)。
