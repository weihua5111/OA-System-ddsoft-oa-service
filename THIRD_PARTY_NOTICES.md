# 第三方组件与许可

本项目在服务端与部署资产中使用以下第三方组件。下表仅列出主要依赖；完整依赖树请以
`./mvnw dependency:tree` 的输出与各组件自带 LICENSE 为准。

主项目许可为 GNU AGPL-3.0（`SPDX-License-Identifier: AGPL-3.0-only`），见 [`LICENSE`](./LICENSE)。
本清单所列组件均依其自身许可使用，**不受**主项目许可约束；两者冲突时以组件自身许可为准。
需要注意的是并入方向：把本项目的 AGPL 代码嵌入更宽松许可的项目，会使该项目整体受 AGPL 约束；
反之把宽松许可组件并入本项目，不影响该组件自身的许可声明。

| 组件 | 用途 | 许可 |
|------|------|------|
| RuoYi-Vue-Plus（上游 cn.ruoyi / xlsea） | 本项目基于其深度重构而来 | MIT，© 2024 xlsea；上游部分仍遵循原始 MIT 许可 |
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
| 流程图渲染字体 | 后端生成 BPMN 流程图 PNG 时的中文字形 | **本仓库不包含任何字体文件**。原 `simhei.ttf`（中易黑体 SimHei，商业字体，不可再分发）已于 2026-12-04 移出版本库；运行时按「`flowengine.workflow.diagram.font-path` → `classpath:font/*.ttf` → 系统 CJK 字体」解析，容器镜像内改用 OFL-1.1 的 Noto Sans CJK。自带字体请使用 OFL 类开源字体（思源黑体 / Noto Sans SC），见 `flowengine-workflow-application/src/main/resources/font/README.md` |
| webtransport4j（io.github.webtransport4j，0.1.0-SNAPSHOT） | IM 模块 WebTransport 真通道（实验性，默认关闭） | 见上游仓库许可；Central 尚无稳定版，jar/pom 随仓库置于 `docker/local-repo/`，仅用于本地 `mvn install` 后编译，运行时需显式开启 `webtransport-enabled` |

## 待确认项

- webtransport4j 为 pre-1.0 SNAPSHOT 且制品随仓库分发，构建不可复现、不经中央仓库审计。IM WebTransport 通道默认关闭（`webtransport-enabled=false`），生产使用前应评估是否改用稳定版或 `-Dwebtransport.enabled=false` 排除该可选依赖。

- kkFileView 源码不随本仓库分发，由使用方自行下载、构建并独立部署；集成与网络配置见 `KKFILEVIEW-INTEGRATION.md`。生产须内网隔离、不直接暴露公网，启用 Host/URL 白名单并跟踪上游 SSRF / 文件读取类安全补丁。
- 若后续调整主项目许可，需同步复核本清单及 `license-brand-baseline.json`。
