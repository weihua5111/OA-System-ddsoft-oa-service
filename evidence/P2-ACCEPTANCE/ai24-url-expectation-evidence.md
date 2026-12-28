# AI-24 URL 样本期望清单问题取证（集成者独立核验，2026-12-28）

> 用途：供用户对 AI-24 期望勘误决策（ask_user id `ask_3ecf8cbc5e4d05f40763ce60`）参考。
> 方法：集成者直接查看 AI-24 受管参考截图 `spec/studio/visual-samples/assets/*-v1.png`，并与 `spec/studio/visual-samples/index.json` 的期望清单、AI-22-R2 官方评测（`evidence/STUDIO-AI-22/r2/eval-results-r2.json`，VLM 启用，10/10 DOM_PLUS_VLM）与 R2 SIR 产物（`evidence/STUDIO-AI-22/r2/eval/sir/*.sir.json`）逐项核对。
> 未修改任何样本/期望清单/夹具/阈值/公式。

## 1. expectedTexts 与参考页实际文字不符（4 个样本，全部导致 textAccuracy<0.98）

| 样本 | 期望文本（index.json 原值） | R2 缺失文本 | 参考截图实际可见 | 判定 |
| --- | --- | --- | --- | --- |
| `url-playwright-docs-intro` | Playwright / Installation / **Documentation** / Getting started | `Documentation` | 顶部导航为 `Docs`（无 `Documentation`）；页面含 Installation / Introduction / Installing Playwright 等；R2 SIR 检索 `Documentation`=0 次 | 期望词与参考页不符（text 3/4=0.75） |
| `url-element-plus-form` | Form / **Basic usage** / API | `Basic usage` | 正文一级小节标题为 `Basic Form`（右侧 CONTENTS 为 Basic Form / Inline Form / Alignment …），无 `Basic usage`；SIR 检索 `Basic usage`=0 次 | 期望词与参考页不符（text 2/3=0.6667） |
| `url-element-plus-calendar` | Calendar / **Basic usage** / API | `Basic usage` | 正文一级小节标题为 `Basic`，右侧 CONTENTS 为 Basic / Controller Type / Custom Content …，无 `Basic usage`；SIR 检索 `Basic usage`=0 次 | 期望词与参考页不符（text 2/3=0.6667） |
| `url-bootstrap-dashboard` | Dashboard / **Overview** / **Weekly** / **Monthly** | `Overview`、`Weekly`、`Monthly` | 页面可见文字为 `Dashboard`、`Share`、`Export`、`This week`、`Section title`、侧栏（Dashboard/Orders/Products/Customers/Reports/Integrations…），无 Overview/Weekly/Monthly；SIR 检索三者均 0 次 | 期望词与参考页不符（text 1/4=0.25） |

## 2. expectedChartTypes 全量缺失（10/10 URL 样本均为空数组）

`index.json` 中 10 个 `kind=url` 样本的 `expectedChartTypes` 全部为 `[]`。其中 `url-bootstrap-dashboard` 参考截图主区明确是一张折线图（`url-bootstrap-dashboard-v1.png` 顶部蓝色折线，x 轴 Sunday…Saturday），AI-22-R2 实际识别 `actualChartTypes=["line"]`，因期望为空按既有 F1 口径 `chartRecognition=0.0`（该样本同时拖累聚合均值 0.90）。

## 3. expectedComponents 与参考页实际控件不符（2 个样本导致 componentMappingCoverage<0.90）

| 样本 | 期望组件（原值含） | R2 缺失组件 | 参考截图实际 | 判定 |
| --- | --- | --- | --- | --- |
| `url-httpbin-form-post` | `… radio, checkbox, **select**, button` | `select` | 页面仅文本输入框 3 个、单选组 Pizza Size（Small/Medium/Large）、复选组 Pizza Toppings（Bacon/Extra Cheese/Onion/Mushroom）、时间输入框、textarea、Submit order 按钮；无原生 `<select>` 下拉框 | 期望组件与参考页不符（comp 7/8=0.875） |
| `url-antd-table` | `… table, **tabs**, button, pagination, link` | `tabs` | 页面顶部为导航菜单（Design / Development / Components / Blog / Resources，非 tabs 控件）+ 左侧菜单栏 + 正文标题/代码块；无 tabs 页签控件 | 期望组件与参考页不符（comp 8/9=0.8889） |

## 4. 单独说明（非期望勘误项，属可见性权衡）

- `url-element-plus-form` / `url-element-plus-calendar` 的期望组件 `code-block` 在 live 页面存在于**折叠的 `<details>`** 内（`detailsOpen=false`，`pre.shiki` 位置 y≈10284，首屏不可见）；AI-22-R2 为修复 MDN Baseline 不可见内容而新增“关闭状态 details 内容剪枝”，导致该组件在 R2 最终（VLM 启用）评测中未产出（comp 0.9 / 0.8571；DOM_ONLY 调参轮为 1.0）。是否保留该期望属口径/可见性决策，不属本文 1–3 的“参考页不存在”类缺陷。

## 5. 影响测算（推算，非正式指标；须在用户批准勘误并改样本后重跑评测确认）

若按“有证据勘误”（仅改期望清单、阈值/公式/样本资产不变）：修正上述 4 个文本项、补充 bootstrap chart expected `["line"]`、移除 httpbin `select` 与 antd `tabs`，则 AI-22-R2 现有结果的聚合口径推算为：

- componentMappingCoverage ≈ 0.9757（≥0.90 达标；剩余缺口 ep-form 0.9、ep-calendar 0.8571 的折叠 details code-block）
- textAccuracy = 1.0（≥0.98 达标）
- chartRecognition = 1.0（≥0.90 达标）
- blockStructureConsistency = 0.9383（≥0.92 达标，不变）
- SSIM = 0.8541（≥0.85 达标，不变）
- 交互元素占位映射 804/804 = 100%（≥90% 达标，不变）
- 未达标/未变项：单样本 SSIM<0.85 的 4 个样本（mdn 0.8092、echarts 0.7613、mui 0.8151、bootstrap 0.8437）→ 收敛 6/10=0.60（fixtures/evaluator 的 diffConvergence 目标 0.90）；逐样本 allPass 预计由 1/10 升至 3/10（playwright、element-plus-form、chakra-table）；人工验收 ≥85% 未执行。

## 6. 证据来源

- 参考截图：`spec/studio/visual-samples/assets/{url-playwright-docs-intro,url-element-plus-form,url-element-plus-calendar,url-bootstrap-dashboard,url-httpbin-form-post,url-antd-table}-v1.png`
- 期望清单：`spec/studio/visual-samples/index.json`（mtime 2026-12-27 23:24，R2 未改动）
- 评测结果：`evidence/STUDIO-AI-22/r2/eval-results-r2.json`、`r2/r2-eval.log`
- SIR：`evidence/STUDIO-AI-22/r2/eval/sir/*.sir.json`
