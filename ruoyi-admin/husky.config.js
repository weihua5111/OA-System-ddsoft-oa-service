{
  "$schema": "https://husky.dev/.huskyrc.json",
  "hooks": {
    // 提交前检查
    "pre-commit": "npm run lint && npm run test:unit -- --run && npx lint-staged",

    // 提交信息验证
    "commit-msg": "npx commitlint --edit $1",

    // 预推送检查（完整质量检测）
    "pre-push": "npm run build && npm run test:integration"
  }
}
