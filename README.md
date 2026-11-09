# 东安智码（DongAn CodeWise）

面向 Windows 7 x64 及以上系统、企业内网环境的 Java 8 桌面 AI 编程助手。客户端不依赖 IDEA、VS Code 或 SVN 插件，负责“读取项目、调用模型、预览修改、确认写入、备份恢复”的闭环；代码审查、编译、测试和提交仍由开发者在原有工具中完成。

## 主要功能

- 选择本地项目并展示过滤后的文件树；支持新建、编辑、移动、复制和删除项目内文件。
- 统一的智码模式与数据库模式；两种模式都支持独立多对话、实时输出和 Loop Agent 工具轨迹。
- 智码模式支持聊天、修改、自动 Agent 三种工作方式。
- 调用兼容 OpenAI `chat/completions` 接口的模型服务，例如 vLLM 部署的 Qwen3-32B。
- AI 修改先展示文件列表与行级 Diff；只有用户确认后才会备份并写入文件。
- 保留原文件编码，支持 UTF-8、UTF-8 BOM 和 GBK 等常见 Windows 项目编码。
- 提供备份管理与恢复功能；审计日志不记录完整源码、完整模型输出或 API Key。
- 数据库模式内置 Oracle 11g/12c、达梦 8 和 H2 驱动，支持自然语言查询、数据库对象树、SQL/结果预览和 CSV/Markdown 导出。
- 数据新增、更新、删除及 DDL 会先展示 SQL 并要求用户确认；危险操作还需手动输入确认文字。

## 支持的文件

可编辑的文本和代码格式包括：

```text
.java .xml .vue .js .ts .sql .properties .yml .yaml .jsp .html
.css .scss .md .txt .json .py .bat .cmd .sh .kt .groovy .gradle
.ini .conf .csv .log
```

下列文件可作为只读上下文发送给模型，不会被 AI 直接写回：

| 类型 | 格式 | 处理方式 |
| --- | --- | --- |
| Word | `.doc`、`.docx` | 提取正文和表格文字 |
| Excel | `.xls`、`.xlsx` | 提取工作表名称、单元格位置和内容 |
| PowerPoint | `.ppt`、`.pptx` | 提取幻灯片文本 |
| PDF | `.pdf` | 提取可选择文字；视觉模型可接收前几页渲染图 |
| 图片 | `.png`、`.jpg`、`.jpeg`、`.gif`、`.bmp`、`.webp` | 读取元信息；安装 Tesseract 后可进行本地 OCR |

## 代码命名规范 Word 文档

在客户端点击“设置”，选择“代码命名规范 Word 文档”，可指定一份 `.doc` 或 `.docx` 文件。

客户端会在每次生成代码修改前重新读取这份文档，并作为模型必须遵守的命名与编写规范发送。该文档仅用于约束生成结果，不会被当作待修改文件。若文档不存在、不可读取或格式不正确，本次生成会直接提示错误，不会静默忽略规范。

## 编辑快捷键

下列快捷键适用于主工作区代码编辑器、独立文件编辑窗口、对话输入框和数据库输入框：

| 快捷键 | 操作 |
| --- | --- |
| `Ctrl + Z` | 撤回 |
| `Ctrl + Y` | 恢复 |
| `Ctrl + C` | 复制 |
| `Ctrl + X` | 剪切 |
| `Ctrl + V` | 粘贴 |
| `Ctrl + A` | 全选 |

对话输入框中，`Enter` 发送消息，`Shift + Enter` 换行。

## 构建

构建环境需要 JDK 8 和 Maven。项目会生成包含所有依赖的可运行 JAR：

```bat
mvn clean package
```

输出文件：

```text
target\ai-coding-client-1.1.3.jar
```

## 运行

使用 Java 8 启动：

```bat
java -jar target\ai-coding-client-1.1.3.jar
```

也可以运行 `run.bat`。若系统未配置 Java 环境变量，请指定 JRE 8 中的 `javaw.exe`：

```bat
"C:\路径\jre8\bin\javaw.exe" -jar "target\ai-coding-client-1.1.3.jar"
```

## 模型配置

启动后点击“设置”填写模型服务信息；配置保存在用户目录：

```text
%USERPROFILE%\.ai-coding-client\config.properties
```

也可参考 `config.example.properties`：

```properties
api.baseUrl=http://127.0.0.1:8000/v1
api.key=
api.model=Qwen3-32B
api.timeoutSeconds=120
api.temperature=0.2
api.maxTokens=8192
api.disableQwenThinking=true
limits.maxFileBytes=200000
limits.maxTotalBytes=800000
limits.maxContextChars=30000
agent.maxTurns=6

# 可选：代码命名规范 Word 文档，仅支持 .doc 或 .docx
coding.conventionDocumentPath=
```

对于 vLLM 部署的 Qwen3，建议保留 `api.disableQwenThinking=true`，以减少思考文本影响结构化 JSON 解析的概率；若服务端不支持该参数，可关闭此项。

## 修改结果格式

修改模式要求模型在 `choices[0].message.content` 中返回 JSON：

```json
{
  "summary": "本次修改说明",
  "changes": [
    {
      "path": "src/main/java/example/UserController.java",
      "newContent": "修改后的完整文件内容"
    }
  ]
}
```

客户端只允许修改用户已选择或 Agent 已确认的项目内文件；路径校验、预览、用户确认和备份均在本地完成。

## 数据库只读问答

进入“数据库查询”工作区，点击“数据库设置”配置 JDBC 连接。客户端每次会读取当前数据库结构，再让模型生成一条 SQL；本地校验只允许单条 `SELECT` 或 `WITH`，拒绝写操作、多语句、注释、`FOR UPDATE` 等危险模式。

建议使用只读数据库账号。开发环境可在数据库设置中点击“初始化本地演示库”，创建 H2 示例数据库。

```properties
db.enabled=false
db.driverClass=com.mysql.cj.jdbc.Driver
db.driverJar=C:/drivers/mysql-connector-j.jar
db.jdbcUrl=jdbc:mysql://server:3306/database
db.username=readonly_user
db.password=
db.schema=
db.maxRows=200
db.queryTimeoutSeconds=30
```

## 本地图片 OCR

纯文本模型读取图片时，客户端会尝试使用本地 Tesseract 识别文字。按以下顺序寻找 OCR 引擎：

1. Java 属性 `ai.coding.ocr.tesseract` 或环境变量 `AI_CODING_OCR_TESSERACT`。
2. 应用目录的 `tools\tesseract\tesseract.exe`。
3. 系统 `PATH` 中的 `tesseract.exe`。

中文和英文识别需要在 `tools\tesseract\tessdata` 中放入 `chi_sim.traineddata` 与 `eng.traineddata`。默认语言为 `chi_sim+eng`，可使用 `AI_CODING_OCR_LANGUAGES` 覆盖。

## 本地 Mock 模型服务

没有内网模型时，可启动本地 OpenAI 兼容 Mock 服务进行验收：

```bat
tools\run-mock-vllm.bat -Port 8000
```

将 API 地址配置为 `http://127.0.0.1:8000/v1`。Mock 服务会对第一个选中文件追加一行注释，可用于验证请求、解析、Diff、备份、写入和恢复流程。

## 打包与验证

```bat
verify-release.bat
```

该命令会执行测试、构建并验证交付包。面向 Windows 7 的单文件 EXE 应内置经过验证的 x64 JRE 8，使目标机器不依赖预装 Java、.NET 或 Visual C++ 运行库。详细部署与验收说明见 `ACCEPTANCE.md`。

## 安全说明

- 只扫描用户选择的项目目录。
- 模型返回路径必须位于项目内，并通过本地校验。
- 修改必须经过用户确认，写入前自动生成 `.ai.*.bak` 备份。
- 命令执行仅限当前项目目录，需经过安全校验和用户确认。
- 不会自动提交 SVN。
- `logs/audit.log` 仅记录事件、路径、数量和模型地址/名称，不记录 API Key、完整源码或完整模型修改内容。
