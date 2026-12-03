# 安全漏洞披露

请勿通过公开 Issue 报告安全漏洞。使用以下任一私有渠道：

- GitHub 仓库的 Security 标签页提交私有漏洞报告（推荐）。
- 邮件：`czyweihua@vip.qq.com`，主题注明「安全漏洞披露」。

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

本项目的许可为 GNU AGPL-3.0（`SPDX-License-Identifier: AGPL-3.0-only`），详见 `LICENSE`。
安全整改不影响许可义务：修复漏洞、打补丁后若对外分发或作为网络服务提供，仍需按 AGPL-3.0
随附对应源码（修改版另需遵守第 13 条）。启动横幅中保留著作权人与源码地址属推荐做法，
方便使用者履行该义务。
