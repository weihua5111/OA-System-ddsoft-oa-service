# STUDIO-AI-23 视觉保真人工评分表（可选人工评审，当前 NOT_MEASURED）

- 目的：补齐 §3.1.1「人工验收 ≥85%」指标；本执行器只做自动化指标，不替代人工主观评分。
- 评分口径：并排查看「参考图 vs 生成页渲染图」，按 0–5 分评分；≥4 分记「达标」；达标样本数 / 总样本数 ≥ 85%（26 样本时 ≥ 23 个）为人工验收通过。
- 当前状态：**NOT_MEASURED**（未采集，不得宣称人工验收已通过）。
- 待填：评审人 / 日期 / 结论。

| 样本 | 类型 | 参考图 | 生成页渲染图 | 评分(0-5) | 是否达标(≥4) | 备注 |
| --- | --- | --- | --- | --- | --- | --- |
| proto-login | prototype | `spec/studio/visual-samples/assets/proto-login-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-login-desktop-playwright.png` | | | |
| proto-workbench | prototype | `spec/studio/visual-samples/assets/proto-workbench-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-workbench-desktop-playwright.png` | | | |
| proto-dashboard | prototype | `spec/studio/visual-samples/assets/proto-dashboard-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-dashboard-desktop-playwright.png` | | | |
| proto-crud-list | prototype | `spec/studio/visual-samples/assets/proto-crud-list-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-crud-list-desktop-playwright.png` | | | |
| proto-tree-table | prototype | `spec/studio/visual-samples/assets/proto-tree-table-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-tree-table-desktop-playwright.png` | | | |
| proto-detail | prototype | `spec/studio/visual-samples/assets/proto-detail-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-detail-desktop-playwright.png` | | | |
| proto-form | prototype | `spec/studio/visual-samples/assets/proto-form-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-form-desktop-playwright.png` | | | |
| proto-approval | prototype | `spec/studio/visual-samples/assets/proto-approval-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-approval-desktop-playwright.png` | | | |
| proto-calendar | prototype | `spec/studio/visual-samples/assets/proto-calendar-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-calendar-desktop-playwright.png` | | | |
| proto-kanban | prototype | `spec/studio/visual-samples/assets/proto-kanban-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-kanban-desktop-playwright.png` | | | |
| proto-report | prototype | `spec/studio/visual-samples/assets/proto-report-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-report-desktop-playwright.png` | | | |
| proto-settings | prototype | `spec/studio/visual-samples/assets/proto-settings-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/proto-settings-desktop-playwright.png` | | | |
| chart-sales-trend | chart | `spec/studio/visual-samples/assets/chart-sales-trend-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/chart-sales-trend-desktop-playwright.png` | | | |
| chart-dept-compare | chart | `spec/studio/visual-samples/assets/chart-dept-compare-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/chart-dept-compare-desktop-playwright.png` | | | |
| chart-category-share | chart | `spec/studio/visual-samples/assets/chart-category-share-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/chart-category-share-desktop-playwright.png` | | | |
| chart-radar-gauge | chart | `spec/studio/visual-samples/assets/chart-radar-gauge-v1.png` | `evidence/P2-ACCEPTANCE/ai21-regression/eval/p2r/render/chart-radar-gauge-desktop-playwright.png` | | | |
| url-httpbin-form-post | url | `spec/studio/visual-samples/assets/url-httpbin-form-post-v1.png` | `evidence/STUDIO-AI-22/r3/eval/render/url-httpbin-form-post-desktop-playwright.png` | | | |
| url-mdn-form-reference | url | `spec/studio/visual-samples/assets/url-mdn-form-reference-v1.png` | `evidence/STUDIO-AI-22/r3/eval/render/url-mdn-form-reference-desktop-playwright.png` | | | |
| url-playwright-docs-intro | url | `spec/studio/visual-samples/assets/url-playwright-docs-intro-v1.png` | `evidence/STUDIO-AI-22/r3/eval/render/url-playwright-docs-intro-desktop-playwright.png` | | | |
| url-antd-table | url | `spec/studio/visual-samples/assets/url-antd-table-v1.png` | `evidence/STUDIO-AI-22/r3/eval/render/url-antd-table-desktop-playwright.png` | | | |
| url-element-plus-form | url | `spec/studio/visual-samples/assets/url-element-plus-form-v1.png` | `evidence/STUDIO-AI-22/r3/eval/render/url-element-plus-form-desktop-playwright.png` | | | |
| url-element-plus-calendar | url | `spec/studio/visual-samples/assets/url-element-plus-calendar-v1.png` | `evidence/STUDIO-AI-22/r3/eval/render/url-element-plus-calendar-desktop-playwright.png` | | | |
| url-echarts-examples | url | `spec/studio/visual-samples/assets/url-echarts-examples-v1.png` | `evidence/STUDIO-AI-22/r3/eval/render/url-echarts-examples-desktop-playwright.png` | | | |
| url-bootstrap-dashboard | url | `spec/studio/visual-samples/assets/url-bootstrap-dashboard-v1.png` | `evidence/STUDIO-AI-22/r3/eval/render/url-bootstrap-dashboard-desktop-playwright.png` | | | |
| url-mui-text-field | url | `spec/studio/visual-samples/assets/url-mui-text-field-v1.png` | `evidence/STUDIO-AI-22/r3/eval/render/url-mui-text-field-desktop-playwright.png` | | | |
| url-chakra-table | url | `spec/studio/visual-samples/assets/url-chakra-table-v1.png` | `evidence/STUDIO-AI-22/r3/eval/render/url-chakra-table-desktop-playwright.png` | | | |
