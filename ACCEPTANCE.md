# Win7 AI Coding Client V1 验收说明

## 1. 交付包

执行：

```bat
verify-release.bat
```

成功后交付目录为：

```text
dist/
  ai-coding-for-win7.exe
  ai-coding-for-win7-1.1.3.jar
  config.properties
  run.bat
  launch4j.xml
  README.md
  ACCEPTANCE.md
  RELEASE_NOTES.md
  logs/
  tools/tesseract/       # 可选，本地 OCR 引擎
```

如果项目根目录存在 `jre8/`，打包脚本会复制到 `dist/jre8/`。建议 Win7 交付时随包携带经过验证的 Windows JRE 8。

如需生成可直接分发的 zip 包，执行：

```bat
package-release.bat
```

输出：

```text
release/
  ai-coding-for-win7-1.1.3.zip
  ai-coding-for-win7-1.1.3.zip.sha256
```

交付前可用 `.sha256` 文件核对压缩包完整性。

## 2. Win7 部署步骤

1. 将 `dist/` 整个目录复制到 Win7 用户机器。
2. 如果用户机器没有 Java 8，把 Windows JRE 8 放到：

```text
dist/jre8/
```

3. 修改 `dist/config.properties`：

```properties
api.baseUrl=http://your-model-host:port/v1
api.key=
api.model=Qwen3-32B
api.timeoutSeconds=120
api.temperature=0.2
api.maxTokens=8192
api.disableQwenThinking=true
limits.maxFileBytes=200000
limits.maxTotalBytes=800000
```

4. 双击 `ai-coding-for-win7.exe` 启动。
5. 打开 `Settings`，点击 `Test` 验证模型服务连通性。

说明：`api.maxTokens` 用于控制模型返回完整文件内容时的最大输出长度；`api.disableQwenThinking=true` 会向 vLLM 发送 `chat_template_kwargs.enable_thinking=false`，减少 Qwen3 输出思考过程导致 JSON 解析失败的情况。如果服务端不支持该参数，可在 `Settings` 中关闭。

## 3. V1 功能验收

| 需求 | 验收方式 |
| --- | --- |
| Win7 可运行 | 在 Win7 + JRE8 环境双击 `ai-coding-for-win7.exe` 启动 |
| 选择本地项目目录 | 点击“选择项目目录”，选择一个 Java 项目 |
| 展示项目文件树 | 选择项目后左侧出现文件树 |
| 忽略无关目录文件 | 确认 `.svn`、`.idea`、`target`、`node_modules`、`dist`、`logs`、`*.class`、`*.jar` 不出现在可选代码树中 |
| 勾选多个代码文件 | 在文件树中勾选 Controller、Service 等多个文件 |
| 项目独立多对话 | 在同一项目新建两个对话并来回切换，确认消息和上下文互不混合；切换到另一项目后列表独立 |
| 三模式流式输出 | 分别使用聊天、修改、自动模式，确认“模型输出”和对话区在请求结束前持续更新 |
| 实时命令终端 | 自动模式允许执行测试命令，确认“命令终端”持续显示命令、stdout/stderr 和退出码 |
| 输入自然语言需求 | 在“修改需求”区域输入需求 |
| 调用 OpenAI Compatible 接口 | `Settings` 中配置 vLLM `/v1` 地址，点击 `Test` 成功 |
| Qwen3 JSON 输出稳定性 | `Settings` 中保持 `Disable Qwen thinking output` 勾选，生成结果应能解析为 JSON |
| 文本模型读取图片文字 | 将 Tesseract 放入 `tools/tesseract/`，勾选含中英文文字的 PNG/JPG，确认模型上下文包含本地 OCR 结果 |
| 返回修改结果 | 点击“生成修改”后展示 AI 修改说明和文件列表 |
| 展示修改前后对比 | 修改预览区域显示左右对比和行级高亮 |
| 用户确认后写入 | 点击“确认写入”后才覆盖本地文件 |
| 写入前自动备份 | 写入后同目录出现 `文件名.ai.yyyyMMdd_HHmmss.bak`；同一秒内多次写入时会自动生成 `.1.bak`、`.2.bak` 等后缀避免覆盖 |
| 支持恢复备份 | 使用“恢复当前文件备份”或 `Backup Manager` 恢复 |
| IDEA 识别修改 | 回到 IDEA 查看 Local Changes |
| 不依赖新版 VSCode/IDEA 插件/Node.js | 仅运行 exe/JRE8，不启动 VSCode/IDEA 插件/Node |

## 4. 推荐完整验收场景

1. 启动客户端。
2. 点击 `Settings`，配置兼容 OpenAI 接口的模型服务。
3. 点击 `Test`，确认连接成功。
4. 点击“选择项目目录”，选择一个 Java 项目。
5. 勾选一个 Controller 和一个 Service。
6. 输入：

```text
给当前接口增加参数校验，保持原有代码风格，修改尽量小。
```

7. 点击“生成修改”。
8. 在预览区检查左右对比。
9. 点击“确认写入”。
10. 在 IDEA 中查看 Local Changes。
11. 手动编译项目。
12. 在客户端里使用 `Backup Manager` 恢复备份，再确认 IDEA 识别恢复后的变更。

## 5. 本地无模型时的 mock 验收

开发机可先启动 mock 服务：

```bat
tools\run-mock-vllm.bat -Port 8000
```

配置：

```properties
api.baseUrl=http://127.0.0.1:8000/v1
api.model=Qwen3-32B
```

mock 服务会给第一个选中文件追加一行注释，用于验证请求、解析、预览、备份、写入和恢复闭环。

## 6. 安全验收点

- 客户端只扫描用户选择的项目目录。
- 模型返回的路径必须属于用户勾选文件，否则拒绝写入。
- 写入前必须用户确认。
- 写入前必须生成备份。
- 自动模式可以在当前项目目录请求执行单条命令；每次启动命令前必须经过安全校验并由用户确认。
- 交互式命令会话只在当前自动任务内存活，任务结束或中断时自动停止。
- 客户端不自动提交 SVN。
- `logs/audit.log` 只记录事件、路径、数量、模型 URL 和模型名，不记录完整源码、完整 AI 修改内容或 API Key。

## 7. 已自动化验证

当前自动化测试覆盖：

- OpenAI Compatible 请求和响应解析。
- API Test 请求。
- 项目文件过滤。
- 项目目录外路径拒绝。
- 模型返回未选中文件拒绝。
- 备份、写入、恢复。
- `Backup Manager` 备份扫描和恢复。
- UTF-8、UTF-8 BOM、GBK 编码保留。
- 行级 diff。
- 审计日志脱敏。

## 8. 数据库查询模式

数据库查询是独立模式，不会使用文件树中的代码文件作为数据库事实来源。
进入“数据库查询”工作区并点击“数据库设置”配置连接后，客户端每次查询都会重新读取当前数据库结构，再由模型生成一条只读 SQL。
客户端会拒绝写操作、多语句、注释、`FOR UPDATE` 等危险查询，并直接展示 SQL、耗时、行数和数据库原始结果。

数据库模式的回答规则：

- 有返回行时，只依据本次查询结果展示内容。
- 没有返回行时，明确提示“未找到符合条件的数据”。
- 数据库连接失败、表结构不足或 SQL 校验失败时，不生成猜测性答案。
- 数据库账号建议使用只读账号，日志不会记录密码、SQL 或查询结果。

Navicat 只是常用的数据库管理工具，不是数据库类型。必须根据实际数据库配置对应 JDBC 驱动类和驱动 JAR，例如 MySQL、SQL Server、PostgreSQL 或 Oracle 使用不同驱动。

当前数据库配置字段：

```properties
db.enabled=false
db.driverClass=
db.driverJar=
db.jdbcUrl=
db.username=
db.password=
db.schema=
db.maxRows=200
db.queryTimeoutSeconds=30
```

数据库驱动 JAR 不包含在当前通用开发包中，确定数据库类型后再将对应驱动随最终交付包一起验证。

开发环境可以在数据库设置中点击“初始化本地演示库”，使用内置 H2 创建本地 `demo-database` 文件夹和 `employee_leave` 示例表，不需要连接远程数据库。

发布自检：

```bat
verify-release.bat
```

会执行测试、生成 exe、组装 `dist/`，并做 exe 启动烟测。

## 9. 本地图片 OCR

客户端自身不实现图像语义理解。对纯文本模型，勾选图片后会调用本地 Tesseract，把识别出的文字作为普通文本上下文发送给模型；图片像素不会发送给纯文本模型。视觉模型仍按原有 `image_url` 格式接收原图。

推荐的随包目录：

```text
dist/tools/tesseract/
  tesseract.exe
  tessdata/
    chi_sim.traineddata
    eng.traineddata
```

客户端也会探测系统 `PATH` 中的 `tesseract.exe`。默认语言为 `chi_sim+eng`，中文语言包不可用时会退回英文；可通过 `AI_CODING_OCR_TESSERACT` 和 `AI_CODING_OCR_LANGUAGES` 环境变量覆盖。未找到引擎或识别失败时，图片仍可作为附件使用，但纯文本模型只能获得文件名、尺寸、大小和失败说明。
