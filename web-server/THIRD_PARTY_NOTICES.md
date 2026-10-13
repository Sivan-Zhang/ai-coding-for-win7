# 第三方组件

本应用使用官方 DeepSeek Harness 的插件体系、Agent 循环、模型适配、会话和压缩机制，版本固定为 **0.2.0-rc.2**。发布包没有使用 Claude Code 泄露源码或 OpenClaude 派生代码。

- DeepSeek Harness / Cordis：MIT；项目 https://github.com/deepseek-ai/deepseek-harness 。各插件许可证保留在 `node_modules/@deepseek-ai/*/LICENSE`。
- Node.js 24.19.0：许可证与其捆绑第三方声明保留在 `runtime/LICENSE`。
- busboy 1.6.0：MIT；上传 multipart 解析。
- yauzl 3.2.0：MIT；ZIP 解压。
- yazl 3.3.1：MIT；ZIP 打包。
- pi-ai、sharp 等为 Harness 的传递依赖，许可证保留在相应 node_modules 中。

完整版本与依赖校验信息见 `package-lock.json`。Windows 和 Linux 包的原生依赖不同，请使用对应平台包。各第三方许可证只授权其相应组件，不替代本项目业务代码的权属约定。
# CodeMirror

网页版离线编辑器使用 CodeMirror 5.65.20（MIT），许可证保留在 `public/vendor/codemirror/LICENSE` 和对应依赖目录。用于兼容较旧浏览器的词法高亮与折叠，不是编译器或语言服务器。项目来源：https://github.com/codemirror/codemirror5 （原仓库已迁移，按锁定 npm 分发包使用）。

## Java数据库/SVN桥接（0.3.0）

隔离执行新增同版本Temurin Linux JDK8，位于runtime/java-linux，保留LICENSE、ASSEMBLY_EXCEPTION、THIRD_PARTY_README和DOWNLOAD.json；与数据库桥接JRE独立，支持管理员配置其他Linux JDK版本。

- Eclipse Temurin OpenJDK8 8u502-b07：GPLv2 with Classpath Exception；运行时LICENSE、ASSEMBLY_EXCEPTION和THIRD_PARTY_README保留在各平台Java目录，DOWNLOAD.json记录官方来源与原压缩包SHA256。来源：https://github.com/adoptium/temurin8-binaries/releases/tag/jdk8u502-b07 。生产应按单位安全基线更新运行时。
- Jackson 2.13.5、H2 2.2.224、SVNKit 1.10.11及其传递依赖：原始许可证、NOTICE和Maven许可声明按组件分别保存于`bridge/licenses/`，避免合并JAR覆盖同名LICENSE。完整构建依赖见bridge/pom.xml。
- Oracle ojdbc6/ojdbc8及达梦驱动沿用本项目原内部部署版本，各组件仍受厂商许可约束。离线包仅供本项目内部部署；公开分发前须单独审核厂商授权，不能将项目自身许可证等同于厂商驱动授权。
- bridge/test-fixture.jar为本项目测试类，用于离线生成微型SVN仓库验证；不是用户数据或真实仓库快照。

