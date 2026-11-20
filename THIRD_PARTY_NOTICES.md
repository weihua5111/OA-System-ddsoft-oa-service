# 第三方组件与许可

本项目在服务端与部署资产中使用以下第三方组件。下表仅列出主要依赖；完整依赖树请以
`./mvnw dependency:tree` 的输出与各组件自带 LICENSE 为准。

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
| kkFileView | 文档在线预览 | 见 `kkfileview/LICENSE`，按其条款单独遵守 |
| 前端字体与图标资产 | 界面呈现 | 见 `assets/` 下对应授权文件 |

## 待确认项

- `dev/maven-mvnd-*` 为本地构建器发行版，不应随仓库分发；发布前需从版本库索引移除。
- `kkfileview` 为 vendored 源码，建议在对外发布时改为独立部署，并单独核对其许可与归属。
- 若后续调整主项目许可，需同步复核本清单及 `license-brand-baseline.json`。
