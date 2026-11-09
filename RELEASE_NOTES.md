# AI Coding Client 0.1.0

## 1.1.3 更新

- 数据库对话列表的当前项改为中文“（当前）”标记，避免字体缺字显示为方框。
- 错误弹窗仅展示简短错误类型；完整原始错误继续写入错误日志，避免超长弹窗影响使用。
- SQL 预览新增“复制 SQL”按钮、右键复制与 Ctrl+C 整段复制。
- 版本号升级为 1.1.3。

## 1.1.2 更新

- 修复数据库 Agent 将“尚未执行”的导出动作误判为已完成，导致后续纠错导出被重复拦截的问题。
- 导出/保存追问新增本地会话状态：能识别当前关联表、区分 COUNT 计数与表明细，并直接导出真实表数据。
- 历史上下文改为“本地状态 + 最近用户意图”，不再让旧导出结论主导当前操作。
- 数据库工作台顶部横栏与智码模式统一标题字号、内边距和按钮基线。
- 版本号升级为 1.1.2。

## 1.1.1 更新

- 数据库查询结果预览继续保留安全行数上限，避免界面卡顿；显式导出会重新流式执行同一条只读 SQL，完整写入 CSV，不再受预览上限影响。
- 大型查询只将列信息和少量样例提供给数据库 Agent；完整结果不再进入模型上下文，减少超时、降速和回答跑偏。
- 数据库结果区增加“打开”“打开所在目录”“保存到...”操作及右键菜单，导出位置清晰可控。
- 两种模式的顶部导航统一布局，智码模式与数据库模式固定在右侧；主输入区使用更醒目的边框和底色。
- 版本号升级为 1.1.1。

## 1.1.0 更新

- 主工作台增加“智码模式 / 数据库模式”切换，数据库功能不再是孤立的查询页。
- 数据库模式复用 Loop Agent 工作方式，可逐步测试连接、搜索表、读取字段、查询数据、生成 SQL 及导出文件。
- 新增数据库对象树、SQL 预览、结果预览、模型输出、工具轨迹和独立数据库对话列表。
- 保留数据库写入人工确认与危险 DDL/删除操作二次确认。
- 备份管理改为后台扫描，窗口立即打开；跳过大型生成目录和符号链接，避免大项目中点击后界面假死。
- 错误日志位于 `%USERPROFILE%\.ai-coding-client\logs\error.log`。
- 版本号升级为 1.1.0，保持 Windows 7 x64 + 内置 JRE8 单文件 EXE 交付方式。

## 早期版本定位

这是 Win7 轻量 AI Coding 客户端的 V1 版本，目标是完成最小可用闭环：

```text
选择项目 -> 勾选文件 -> 输入需求 -> 调用内网 vLLM/Qwen3-32B -> 预览修改 -> 确认备份写入 -> IDEA 查看本地变更
```

## 主要能力

- Windows exe 交付，Java Swing + Java 8 兼容路线。
- 支持配置 OpenAI Compatible `/v1/chat/completions` 接口。
- 支持 Settings 中测试模型接口连通性。
- 支持配置最大输出 token，并默认为 vLLM/Qwen3 请求关闭 thinking 输出，提升 JSON 返回稳定性。
- 支持项目文件树和多文件勾选。
- 每个项目支持多个独立对话，可新建、切换并自动迁移旧的单会话历史。
- 右侧增加实时模型输出和命令终端，命令 stdout/stderr 在进程运行期间持续显示。
- 聊天、修改、自动三种模式统一接入流式输出；自动工具轨迹逐轮刷新。
- 图片附件支持本地 Tesseract OCR，纯文本模型可读取截图中的中英文文字；未安装引擎时安全退化为图片元信息。
- 视觉模型仍可通过 OpenAI Compatible `image_url` 消息接收原图。
- 自动忽略 `.svn`、`.idea`、`target`、`node_modules`、`dist`、`logs`、`*.class`、`*.jar` 等无关文件。
- 模型返回 JSON 后解析 `summary` 和完整 `newContent`。
- 只允许模型修改用户已勾选文件。
- 支持左右对比和行级高亮。
- 写入前自动备份。
- 支持当前文件恢复和 Backup Manager 扫描恢复历史备份。
- 保留 UTF-8、UTF-8 BOM、GBK 文件编码。
- 写安全审计日志到 `logs/audit.log`，不记录完整源码和 API Key。
- 提供 mock vLLM 服务用于开发机离线验收。

## 交付内容

release zip 中包含：

```text
ai-coding-client.exe
ai-coding-client-1.1.0.jar
config.properties
run.bat
launch4j.xml
logs/
tools/tesseract/  (可选 OCR 引擎与语言包)
jre8/  (内置 Windows 7 x64 Java 8 运行时)
RUNTIME.txt
README.md
ACCEPTANCE.md
RELEASE_NOTES.md
```

交付包已内置经过 Win7 验证范围的 Windows x64 Java 8 运行时；目标电脑无需另行安装 Java。请直接解压整个压缩包后运行 `ai-coding-client.exe`，或先运行 `run.bat` 排查启动报错。

## 已自动化验证

执行：

```bat
verify-release.bat
```

当前通过项：

- 单元测试。
- exe 构建。
- dist 目录组装。
- exe 启动烟测。
- release zip 生成和 SHA256 校验文件生成。

## 仍需现场验证

以下能力依赖真实内网环境，需要在目标环境验收：

- Win7 + JRE8 启动。
- 内网 vLLM/Qwen3-32B 接口连通。
- 企业 Java/SVN 项目真实文件修改。
- IDEA Local Changes 识别。
- 人工编译验证。
