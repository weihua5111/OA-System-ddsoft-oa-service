# 参与开发

## 开发与提交约定

- 分支：功能开发从 `main` 切出，完成后通过 Pull Request 合并。
- 提交：一个提交只做一件事，提交信息用中文说明动机。
- 注释：解释「为什么」这样写，不复述代码；不写日期、作者名或 AI 生成标识。
- 测试：涉及权限、文件访问、签名验签、公式求值的改动必须补对应测试。
- 架构：业务模块按 `xxx-api / xxx-application / xxx-domain / xxx-infrastructure` 四件套组织；
  新增类前先确认同全限定名是否已存在，避免制造重复类。

## 本地验证

```bash
# 单元测试与架构门禁
./mvnw -B verify -Pci

# 重复全限定类名门禁；存量清理完成前可能失败，请先查看输出再决定是否阻断
./mvnw -B validate -Parch-guard
```

CI 会在 Pull Request 上自动执行构建、ArchUnit 门禁、密钥扫描与依赖漏洞扫描。

## 许可

本项目采用 DDSoft Source-Available License 2.2，属于源码可见许可，**不是 OSI 开源许可**。
贡献代码即表示同意将该贡献纳入同一许可。提交前请阅读 `LICENSE` 与 `CLA.md`。
