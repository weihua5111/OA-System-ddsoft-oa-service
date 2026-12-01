# 第三方组件与许可

本项目在服务端与部署资产中使用以下第三方组件。下表仅列出主要依赖；完整依赖树请以
`./mvnw dependency:tree` 的输出与各组件自带 LICENSE 为准。

主项目许可为 GNU AGPL-3.0（`SPDX-License-Identifier: AGPL-3.0-only`），见 [`LICENSE`](./LICENSE)。
本清单所列组件均依其自身许可使用，**不受**主项目许可约束；两者冲突时以组件自身许可为准。
需要注意的是并入方向：把本项目的 AGPL 代码嵌入更宽松许可的项目，会使该项目整体受 AGPL 约束；
反之把宽松许可组件并入本项目，不影响该组件自身的许可声明。

| 组件 | 用途 | 许可 |
|------|------|------|
| Spring Boot / Spring Framework | 应用框架 | Apache License 2.0 |
| MyBatis / MyBatis-Plus | 数据访问 | Apache License 2.0 |
| Sa-Token | 认证与授权 | Apache License 2.0 |
| Flowable | 工作流引擎 | Apache License 2.0 |
| GraalJS（org.graalvm.js） | JDK 25 下的 JSR-223 公式求值 | Universal Permissive License 1.0 / MIT |
| Lombok | 编译期代码生成 | MIT |
| MapStruct | 对象映射 | Apache License 2.0 |
| Redisson | Redis 客户端 | Apache License 2.0 |
| Hutool | 通用工具 | MIT |
| Apache POI / FastExcel | Excel 读写 | Apache License 2.0 |
| kkFileView（上游 cn.keking/kkFileView） | 文档在线预览 | Apache-2.0，许可文本随使用方自行获取的发行包提供 |
| 前端字体与图标资产 | 界面呈现 | 见 `assets/` 下对应授权文件 |

## 待确认项

- `dev/maven-mvnd-*` 为本地构建器发行版，不应随仓库分发；发布前需从版本库索引移除。
- kkFileView 源码不随本仓库分发，由使用方自行下载、构建并独立部署；集成与网络配置见 `KKFILEVIEW-INTEGRATION.md`。生产须内网隔离、不直接暴露公网，启用 Host/URL 白名单并跟踪上游 SSRF / 文件读取类安全补丁。
- 若后续调整主项目许可，需同步复核本清单及 `license-brand-baseline.json`。
