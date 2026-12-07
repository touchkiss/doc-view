# Doc View

从 Java 源码生成接口文档的 IntelliJ IDEA 插件。无需启动业务服务，即可在 IDE 中查看参数结构、生成 Markdown 与请求示例，并上传到 YApi、ShowDoc 或语雀。

本仓库基于 [liuzhihang/doc-view](https://github.com/liuzhihang/doc-view) 扩展维护，包含 IDEA MCP 工具、项目文档导出、JSON5 与 cURL 等能力。本文描述当前分支；上游插件市场版本的功能与兼容范围可能不同。

## 功能

| 场景 | 支持内容 |
| --- | --- |
| 接口解析 | Spring MVC Controller、Feign 接口、Dubbo 服务 |
| 数据结构 | POJO、record；安装 Protocol Buffers 插件后支持 Proto message 结构解析 |
| 源码元数据 | 标准 JavaDoc、Swagger / OpenAPI、Validation、Spring 参数注解 |
| 源码注释 | Java Javadoc、Kotlin KDoc、Proto 注释、Java 批量和包注释、模板、词典、选区翻译与 AI 项目术语 |
| 文档输出 | Markdown 预览、复制、单独或批量导出；JSON 与带字段说明的 JSON5 示例 |
| 原生 HTTP Client 增强 | `.http` / `.rest` 请求体 JSON5 编辑、单条运行、Run All、Convert to cURL and Copy |
| 请求示例 | Spring / Feign 的 cURL、IDEA HTTP Client 请求和 Postman Collection；Proto RPC 的 gRPC 请求文本 |
| 模板 | Spring、Dubbo、POJO 三类可定制模板，提供变量目录和示例预览 |
| 平台集成 | YApi、ShowDoc、语雀（YuQue） |
| Agent 接入 | 通过 IDEA MCP 上传 Controller 文档、读取 YApi 详情或按业务 URL 查重 |

预览、复制和导出接口文档时只读取源码。通过预览工具栏的 **重新生成注释**，可以选中 Java 接口说明、请求参数或请求/响应字段，生成并编辑候选说明，确认后写回对应 Javadoc 并刷新预览。在 `Doc Editor` 中，**源码注释**显示实际写在声明上的正文，**补充说明**只读展示校验范围、枚举引用、OpenAPI 等来源。字段显示「未写注释」时，可为可写声明新增注释。提交源码注释单元格，或点击字段行的 **重新生成**，会写回该字段的注释。不关联可写源码的行仍可用于 Markdown 草稿。「必填」根据源码和生成设置计算，只读展示并用于 Markdown 导出。光标位于字段时会定位到该行，也可通过 **整类注释** 生成类说明与直接声明的字段说明，勾选后一次写回。复制 JSON 仍按类型结构生成示例。

## 生成源码注释

- 在编辑器右键选择 **注释 → 生成注释**，选中文本时该项显示为 **翻译选区**。光标所在的 Java 或 Kotlin 声明会生成文档注释。选中文本时可查看翻译结果，或将中文替换为英文命名。Java 支持多光标、record 组件和后台批量生成，Proto 支持单项和批量成员注释，Java 源码目录支持生成 `package-info.java`。
- 在 **设置 → 工具 → Doc View → 源码注释与 AI** 配置模板、词典、翻译及大模型，可导入原插件导出的 `easy_javadoc.json`。已有注释默认跳过，可设为补齐缺失标签或强制覆盖。默认使用 `Ctrl+\`，快捷键可在 Keymap 中配置。通用大模型支持填写基础地址（如 `http://127.0.0.1:8317/v1`）或完整的 `/chat/completions` 地址。本地服务无需认证时，密钥可留空。
- 在 **工具 → Doc View 源码注释 → AI 分析项目术语** 启动分析。确认后，插件抽取项目 Java/Kotlin 源码中的最多 400 个声明标识符，向配置的模型请求候选术语。可以编辑、勾选并逐条保存到当前项目或全局。项目映射按本机项目目录区分，生成注释时优先采用项目释义。已有映射默认不勾选。

源码注释功能基于 [Easy Javadoc](https://github.com/starcwang/easy_javadoc/tree/4facf16a83093308da805ca9792bdffc07296139) 4.5.9，另包含本地分支的多光标、record、Proto 和后台批量生成能力。插件内附 Apache-2.0 许可与来源说明。

## 安装与环境

### 安装当前分支构建

1. 获取本分支构建的插件 ZIP，或按下文自行构建。
2. 在 IDE 中打开 **Settings / Preferences → Plugins → 齿轮菜单 → Install Plugin from Disk…**。
3. 选择 `build/distributions/` 下的 ZIP，按 IDE 提示完成安装。

当前构建配置使用 Java 25，并依赖本机 `/Applications/IntelliJ IDEA.app`，目标平台为 IntelliJ IDEA Ultimate 2026.3。插件声明最低 build 为 `263`，未设置上限；该声明不代表所有后续 IDE 版本均已验证兼容。

插件依赖 Java、Markdown 和 JCEF 模块；Protocol Buffers 为可选依赖。当前开发版本号为 `1.99.99`，用于避免被上游市场版本覆盖，不代表上游发布版本。

如需安装上游版本，可在 Plugins 中搜索 `Doc View`，或访问 [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/15305-doc-view)。本分支新增功能请使用对应分支构建。

## 快速使用

### 查看、复制和导出

1. 在已打开的 Java 项目中等待 IDE 索引完成。
2. 将光标放在受支持的类或方法上，右键选择 **预览文档**。项目树右键菜单顶部也提供相同入口，操作对象为当前选中的文件、类或方法。
3. 在预览中查看参数表和请求、返回示例，使用工具栏复制、导出或上传。

右侧 **Doc View** 工具窗口提供按模块、类、方法组织的文档目录，可刷新、跳转源码和批量操作。若菜单未出现，先检查光标位置、类或方法是否受支持，以及索引是否完成。

需要调整文档草稿或复制实体 JSON 时，在 IDEA 的 **查找操作** 中搜索 **编辑文档**。

### 生成请求示例

将光标放在 Spring / Feign 接口方法上，右键选择 **复制为**：

- **curl**：复制 cURL 命令，地址使用项目设置中的 Copy cURL 域名。
- **rest**：复制可粘贴到 IDEA `.http` 文件的请求，地址使用 `{{host}}` 变量。
- **rest (JSON5)**：同样生成 `.http` 请求，并将请求体字段描述输出为注释。
- **postman**：复制仅包含当前接口的 Postman Collection JSON。打开 Postman 的 **Import**，粘贴并导入，再为 `{{host}}` 设置实际地址。JSON 请求体使用标准 JSON 加字段说明注释；Postman 的 raw JSON 模式发送前会移除注释。

在 `.proto` 文件的 RPC 方法上右键，**复制为** 提供：

- **curl**：生成 `curl -X GRPC` 文本，供支持此语法的客户端使用；它不是 `grpcurl` 命令，普通 cURL 不能直接用它完成原生 gRPC 调用。
- **rest**：生成 IDEA HTTP Client 的 `GRPC` 请求，地址使用项目设置中的 gRPC cURL 域名。
- **rest (JSON5)**：生成同样的 gRPC 请求，并在请求前列出可识别的字段说明；请求体保持标准 JSON。

目前 gRPC 不支持复制为 Postman Collection。gRPC 示例沿用现有 Proto 解析逻辑，嵌套消息、跨文件引用等复杂结构可能无法完整展开；生成后请核对请求体。IDEA 中运行 gRPC 请求还需启用相应的 HTTP Client、Protocol Buffers 和 gRPC 支持。

在 Doc View 工具窗口目录中也可右键选择 **HTTP Client** 生成请求文件。生成的参数值均为示例，执行前需按实际环境填写。

三个域名可在 Doc View 常规设置中分别配置：

| 配置 | 用途 | 留空时的默认值 |
| --- | --- | --- |
| Copy cURL 域名 | 右键复制的 HTTP cURL | `http://localhost:8080` |
| 文档 cURL 域名 | 预览、导出及上传文档中的 cURL 示例 | `{{host}}` 占位符 |
| gRPC cURL 域名 | 右键复制的 gRPC cURL 和 HTTP Client 请求 | `http://localhost:9090` |

HTTP REST Request 和 Postman 输出保留 `{{host}}`，不使用以上域名设置。

### 在 HTTP 文件中使用 JSON5

本分支已合入 REST Client X：启用 IDEA 原生 HTTP Client 后，普通 HTTP 请求的 JSON 请求体直接支持注释、单引号、无引号键和尾逗号，无需额外标记。原生单条运行、**Run All Requests in File** 与左上角 **Convert to cURL and Copy** 均转换为标准 JSON，源文件注释保留。

功能随 Doc View 一起安装；安装前请卸载独立的 REST Client X，安装后重启 IDEA，避免重复接管原生执行和复制动作。HTTP Client 是可选依赖，未启用时不加载该增强。示例与已知边界见 [HTTP JSON5 使用说明](docs/user-guide/http-json5.md)。

### 导出项目文档

在 Doc View 工具窗口选择 **导出 → 导出项目文档**，扫描当前项目中可导出的接口，并写入项目根目录：

```text
docs/doc-view/
├── index.md       # 接口索引
└── apis/          # 接口 Markdown 页面
```

项目导出与普通 Markdown 导出不同，输出位置固定为 `docs/doc-view/`。导出器会检查已有文件的生成标记和内容摘要；目标文件存在冲突时取消覆盖并提示。需要手工维护的说明建议放在其他文件中。

## 设置与模板

项目设置入口为 **Settings / Preferences → Tools → Doc View**，包含常规行为、生成规则、模板与输出、平台集成。界面名称会随 IDE 语言变化。

- **常规设置**：快捷图标、扫描行为、cURL 域名和 URL 重写规则。
- **Generation Rules**：配置名称、描述、必填信息、字段名等生成规则，读取标准注释和注解；不再使用插件专属 JavaDoc 标签。
- **Template and Output**：编辑 Spring、Dubbo、POJO 模板，设置独立实体、层级前缀和合并导出。
- **Platform Integrations**：分别配置当前项目的 YApi、ShowDoc 和语雀。

模板支持 `${DocView.name}`、`${DocView.requestJson5}`、`${DocView.curlExample}` 等变量，也可遍历结构化参数列表自定义表格。变量说明、预览方法和完整示例见 [Markdown 模板教程](docs/user-guide/templates.md)。

自定义模板用于预览、复制、导出及 ShowDoc、语雀上传。YApi 的请求字段、返回结构和描述正文由独立逻辑生成，修改模板不会改变 YApi 上传布局。

## 上传到文档平台

先在 **Doc View → Platform Integrations** 下配置目标平台，再通过预览工具栏或工具窗口上传。

| 平台 | 需要配置 |
| --- | --- |
| YApi | 在共享 Token 列表中选择本工程使用的配置，或填写仅本工程使用的站点、项目 ID 和 Token |
| ShowDoc | 服务地址、API Key、API Token |
| 语雀 | 站点地址、API 地址、团队或用户标识、知识库标识、Token |

在 **Doc View → Platform Integrations → YApi Settings** 中点击 **添加共享 Token**，填写站点、YApi 项目 ID、Token 和可选名称。可继续添加多个项目，再从下拉列表选择当前工程的默认项并点击 **Apply**。从旧项目配置添加时会预填原值。编辑共享项会更新所有引用它的工程。

共享 Token 列表保存在 IDEA 本机配置目录的 `options/DocViewYApiProfiles.xml` 中，使用共享项的工程仅保存引用 ID。旧的工程级配置仍可使用。仅本工程的 YApi、ShowDoc、语雀凭据分别保存在项目的 `.idea/DocViewYApiSettings.xml`、`DocViewShowDocSettings.xml`、`DocViewYuQueSettings.xml`。

## IDEA MCP 接入

在 IDEA 设置中搜索 **MCP Server**，启用 IDEA 内置服务，使用该页面提供的配置连接客户端。已连接 IDEA 的客户端更新插件后刷新工具列表即可。原先单独配置 Doc View 的客户端，请移除旧的 `doc-view` 连接，改用 IDEA 连接。

| 工具 | 参数 | 行为 |
| --- | --- | --- |
| `upload_yapi_api_doc` | `reference`，可用 `projectPath` 选择工程 | 将 Java 类或方法的接口文档上传到所选工程配置的 YApi，按结果返回 `created`、`updated`、`skipped`、`failed` |
| `get_yapi_api_doc` | `url` | 读取形如 `https://yapi.example.com/project/42/interface/api/123` 的详情链接，返回说明、请求参数、请求体、响应体及原始文档链接 |
| `find_yapi_api_docs` | `url`、可选 `method`，可用 `projectPath` 选择工程 | 按业务路径跨分类查找，返回 `found` 和全部匹配项，每项含 HTTP 方法和 YApi 详情链接 |

上传时，`reference` 可填写 `com.example.OrderController` 或 `com.example.OrderController#list`。类级引用会处理全部受支持的方法，同名重载会返回歧义错误。

读取详情时按链接的站点（含端口和部署路径）及 YApi 项目 ID 匹配共享 Token，对应的代码工程可以关闭。已打开工程的旧配置也可用于读取。

查重时传入业务路径或完整业务 URL，例如 `/orders/detail` 或 `https://api.example.com/orders/detail?id=123`。工具忽略查询参数和片段，按文档中的路径精确匹配。它先查当前工程，命中即返回；未命中则遍历其余配置并返回所有匹配项。多个工程打开时，可用 `projectPath` 指定当前工程。部分项目查询失败会返回 `complete: false` 及失败清单，全部查完且无匹配才返回 `found: false`。上传始终只使用当前工程的配置。

## 本地开发

菜单、文档生成、源码写回和上传的代码入口见[架构与实现导航](docs/superpowers/specs/2026-11-24-plugin-architecture.md#实现导航)。

准备 JDK 25 和本地 IntelliJ IDEA。`build.gradle` 中的 `localIde` 当前指向 macOS 安装路径；其他安装位置需先调整该配置。构建使用仓库自带的 Gradle Wrapper。

```bash
# 启动加载插件的沙箱 IDE
./gradlew runIde

# 构建可安装 ZIP，输出到 build/distributions/
./gradlew buildPlugin

# 运行测试（含解析回归测试）
./gradlew test

# 对配置的本地 IDE 执行插件兼容性检查
./gradlew verifyPlugin
```

`verifyPlugin` 默认使用离线模式并检查配置的本地 IDE；通过该检查不等同于覆盖所有 JetBrains 产品和 IDE 版本。

## 项目来源与许可

- 上游项目：[liuzhihang/doc-view](https://github.com/liuzhihang/doc-view)
- 本仓库：[touchkiss/doc-view](https://github.com/touchkiss/doc-view)
- 更新记录：[CHANGELOG.md](CHANGELOG.md)
- 开源许可：[MIT](LICENSE)

感谢原作者 Liu ZhiHang 以及所有参与开发、反馈和改进的贡献者。
