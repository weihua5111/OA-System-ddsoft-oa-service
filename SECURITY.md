# 安全漏洞披露

请勿通过公开 Issue 报告安全漏洞。使用以下任一私有渠道：

- GitHub 仓库的 Security 标签页提交私有漏洞报告（推荐）。
- 邮件：`18826425029@qq.com`，主题注明「安全漏洞披露」。

## 响应承诺

- 3 个工作日内确认收到并评估影响范围。
- 确认为漏洞后，先完成修复与验证，再对外披露细节。
- 披露时感谢报告人；如报告人希望匿名，予以尊重。

## 支持的版本

仅对最近一个发布版本提供安全修复。旧版本请升级后再提交问题。

## 已知安全基线

生产部署必须按 [`PRODUCTION-SECURITY.md`](./PRODUCTION-SECURITY.md) 注入全部密钥类环境变量。
密钥自检在 prod 等 profile 默认 fail-fast；dev profile 为本地开箱用默认放行
（在 `application-dev.yml` 显式覆盖为 `false`），要在 dev 验证严格模式设 `FLOWENGINE_ENFORCE_SECRETS=true`。
随源码分发的默认值一律视为已公开，不得用于生产。

本项目的许可为《思软开放许可协议 1.0》（`LicenseRef-SiRuan-Open-1.0`），详见 `LICENSE`。
启动成功时打印的「技术支持」运行标识属许可条件，安全整改时不得将其删除、注释、抑制或
过滤（例如通过日志级别、logback 配置或容器日志采集规则屏蔽），详见 `LICENSE` 第 2.3 条。
