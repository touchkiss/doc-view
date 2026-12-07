# 都用上 AI 了，我怎么还在 IDEA 里点右键？

![AI 原生人才招聘会上，Codex 和 Claude Code 面试穿着纸壳机器人装的 IDEA。桌下，两位面试官的线都插在 IDEA 的 MCP 工具箱上。](images/doc-view-introduction/idea-agent-interview.png)

> 「订单详情传哪个单号？」  
> 「母订单号。你等我看一眼有没有下划线。」  
> 「既然都打开 IDEA 了，顺手发条 cURL 呗。」

当然可以问 Agent。但光标都落在方法名上了，再输入“请帮我找到订单详情接口”，多少有点当着面给人打电话的意思。**Doc View** 就是个 IDEA 插件，专门省这几步。

## 接口文档，从技术方案阶段就能有

拿 ecommerce-order 的订单详情举例。写技术方案时，先把路由、请求和响应 DTO 定下来，业务逻辑留到评审后实现。在 Controller 方法上右键选 **Doc View → 预览文档**，就能看到请求头要带 `auth_uid`，请求体里那个母订单号叫 `main_order_no`。把文档同步到 YApi，评审时大家就能对着同一份接口聊。手填参数表或让模型凭需求起草时，最容易漏的恰好就是这些细节。

![订单详情接口实拍：请求头、必填字段和带注释的示例](images/doc-view-introduction/order-detail-preview.jpg)

插件直接读 IDEA 的项目索引和 PSI，无需启动服务，也不用给老项目挨个补 Swagger 注解。**生成接口文档，模型消耗 0 token。**

几个省心的小细节：Validation 里的非空、长度和范围会跟进文档；Jackson 改过名、忽略过的字段会反映在 JSON 示例里；Javadoc 的 `@see` 指向枚举时，还能展开取值说明。至于漏写的 Java 注释，把光标放在声明上按 `Ctrl+\` 就能生成，需要润色业务含义时再请大模型帮忙。[Controller 实拍](images/doc-view-introduction/order-detail-controller.jpg) · [字段编辑器实拍](images/doc-view-introduction/order-detail-fields.jpg)

## 那条 cURL 呢？

还在刚才的右键菜单里。临时发给同事就复制 **cURL**，经常调试就复制 **REST Request** 存进 `.http`。Doc View 扩展了 IDEA 原生 HTTP Client，普通 HTTP 请求体可以写 JSON5：字段旁边放心留注释，发送时会转成标准 JSON。写 gRPC 的同事也有份，在 `.proto` 的 RPC 方法上能直接复制 IDEA 的 `GRPC` 请求。

## 我点右键，Agent 怎么办？

Doc View 把查找、读取、上传 YApi 文档的工具注册进了 **IDEA 内置 MCP Server**。配好 YApi，接上 IDEA，Codex、Claude Code 这类支持 MCP 的 Agent 就能调用同一套插件能力。

于是，写方案时可以直接说：“把订单详情接口同步到 YApi，把链接补进方案。”插件从当前工程生成并上传文档，Agent 找到链接，接着编辑方案。以前在两个窗口之间搬运链接的那个人，终于可以先喝口水。

我觉得 AI 最值得用的地方之一，就是帮自己把每天重复的几步做成工具。翻 DTO、抄字段、拼请求，这套流程哪一步都不难，架不住每个接口都要来一遍。把它做成 IDEA 的一个动作，人能点，Agent 也能调。至于 IDEA 有没有融入 AI 时代？桌子底下那两根线，面试官要不先拔了再聊？

[安装当前扩展分支](../README.md#安装与环境)
