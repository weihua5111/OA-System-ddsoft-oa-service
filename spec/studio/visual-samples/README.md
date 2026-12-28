# STUDIO-AI-24 视觉参考样本集（P2 前置，AI-21 / AI-22 / AI-23 共用）

本目录是规划文档 `docs/ai-native/STUDIO-AI-FREE-GENERATION-PLAN.md` §5 **STUDIO-AI-24** 的受管产出：
视觉复刻（图 / URL → 同款低代码页面）的参考样本集与评测夹具配置，供：

- **STUDIO-AI-21（图片复刻）**：12 类页面原型参考截图 + 4 个含图表参考页，作为“图片 → SIR → Catalog 映射 → 视觉 diff”的输入与验收样例；
- **STUDIO-AI-22（URL 复刻）**：10 个公开/开源许可页面 URL 参考截图与来源/许可说明（含 STUDIO-AI-24-S1 追加的 2 个）；
- **STUDIO-AI-23（P4 视觉保真评测）**：复用同一夹具口径（视口 / DPR / 禁动画 / 字体策略 / 截图等待 / 指标口径）做可复现评测。

## 文件

| 文件 | 说明 |
| --- | --- |
| `index.json` | 样本集索引（`schemaVersion=studio.visual-samples/v1`，`sampleSetVersion=1.0.0`）：顶部统计 + `samples[]`，每个样本含 `id/name/kind/archetype/source/sourceType/license/viewport(1440x900)/expectedComponents/expectedTexts/expectedChartTypes/fixtureRef/assetPath/assetType/captureStatus/assetSha256/assetBytes/assetDimensions/notes`。 |
| `fixtures.json` | 夹具配置（`schemaVersion=studio.visual-fixtures/v1`）：视口 1440×900、DPR 1、禁用动画、字体策略、截图等待条件、指标口径与阈值（§3.1.1 初版目标）、按 kind 适配。 |
| `assets/` | 受管资产，文件名 `<sample-id>-v1.<png|svg>`；`captureStatus=captured` 为真实 1440×900 PNG 截图，`pending` 为确定性占位 SVG（并在条目 `captureError` 记录原因）。 |
| `README.md` | 本文件。 |

## 样本构成（26 个，≥20）

| kind | 数量 | archetype | 来源 | 许可 |
| --- | --- | --- | --- | --- |
| `prototype` | 12 | 12 类页面原型：`login / workbench / dashboard / crud-list / tree-table / detail / form / approval / calendar / kanban / report / settings` | `ddsoft-oa-web/src/views/studio/core/layout/dsl/prototypes.ts`（STUDIO-AI-04 页面原型 DSL），由 `build_visual_samples.mjs` 内置确定性 HTML 渲染器渲染后由本机 Chromium 截图 | Project-owned（前端仓库自有代码） |
| `chart` | 4 | `chart`（`chart-sales-trend / chart-dept-compare / chart-category-share / chart-radar-gauge`，覆盖 line/area/bar/pie/radar/gauge） | `scripts/ai-native/visual-samples/build_visual_samples.mjs#buildChartSamples` 生成的确定性内联 SVG 页面 | Project-owned（本仓库脚本生成，无第三方素材） |
| `url` | 10 | `form / detail / crud-list / calendar / report / dashboard`（映射到最接近的原型类目） | 公开或开源许可文档/示例页面（见下表） | 各站点许可，仅作只读内部评测参考，不转存为产品素材、不热链 |

### URL 样本来源与许可（只读 GET 首屏 1440×900；抓取前检查 robots.txt）

| 样本 id | archetype | URL | 许可 / 使用说明 |
| --- | --- | --- | --- |
| `url-httpbin-form-post` | `form` | https://httpbin.org/forms/post | MIT（httpbin 开源公开演示服务） |
| `url-mdn-form-reference` | `detail` | https://developer.mozilla.org/en-US/docs/Web/HTML/Element/form | CC-BY-SA-2.5（MDN 文档；保留署名） |
| `url-playwright-docs-intro` | `detail` | https://playwright.dev/docs/intro | Apache-2.0（Playwright 文档站点） |
| `url-antd-table` | `crud-list` | https://ant.design/components/table | MIT（Ant Design） |
| `url-element-plus-form` | `form` | https://element-plus.org/en-US/component/form.html | MIT（Element Plus） |
| `url-element-plus-calendar` | `calendar` | https://element-plus.org/en-US/component/calendar.html | MIT（Element Plus） |
| `url-echarts-examples` | `report` | https://echarts.apache.org/examples/en/index.html | Apache-2.0（Apache ECharts） |
| `url-bootstrap-dashboard` | `dashboard` | https://getbootstrap.com/docs/5.3/examples/dashboard/ | MIT（代码）/ CC-BY-3.0（文档） |
| `url-mui-text-field` | `form` | https://mui.com/material-ui/react-text-field/ | MIT（Material UI / MUI） |
| `url-chakra-table` | `crud-list` | https://chakra-ui.com/docs/components/table | MIT（Chakra UI） |

> STUDIO-AI-24-S1（2026-12-27）追加 `url-mui-text-field` 与 `url-chakra-table` 两个公开页面样本，使 URL 样本达到 10 个（满足 STUDIO-AI-22 验收要求「≥10 个公开/已授权页面 URL」）；既有 24 个样本及其资产未改动。

> 版权合规：URL 截图仅用于内部视觉复刻评测参考；不将截图/页面素材再分发或用于产品内置资源。生成链路（AI-21/22）对外链图片/图标默认转存受管资产或占位，不热链外网。样本不含未脱敏真实个人敏感信息（原型内均为演示数据，联系电话为掩码 `138****0000` / `139****1111`）。

## 消费方式

```jsonc
// 以 index.json 为例（伪代码）
const index = JSON.parse(read("spec/studio/visual-samples/index.json"));
const fixtures = JSON.parse(read("spec/studio/visual-samples/fixtures.json"));

// AI-21：取 12 类原型 + 图表参考图
const imageSamples = index.samples.filter(s => s.kind === "prototype" || s.kind === "chart");
// AI-22：取 URL 样本（优先 captured；pending 样本仅作规格占位，需按 sourceUrl 重新抓取）
const urlSamples = index.samples.filter(s => s.kind === "url" && s.captureStatus === "captured");
// 夹具：按样本 fixtureRef 取
const fixture = fixtures.fixtures[sample.fixtureRef];
// 资产绝对/仓库路径：spec/studio/visual-samples/<sample.assetPath>
```

- 验收阈值：`fixtures.json -> fixtures.<id>.metrics`（与规划文档 §3.1.1 初版目标一致：图片 组件映射≥0.85 / 文本≥0.95 / 图表识别≥0.90 / 区块结构≥0.90 / SSIM≥0.80 / ≤3 轮收敛≥0.85 / 人工验收≥0.85；URL 组件映射≥0.90 / 文本≥0.98 / 图表识别≥0.90 / 区块结构≥0.92 / SSIM≥0.85 / 交互元素映射≥0.90）。P4 由 AI-23 实测后只升不降地固化。
- 视觉 diff 渲染口径统一由后端 Playwright 渲染 Studio 草稿预览模式（1440×900 / DPR 1 / 禁动画 / `document.fonts.ready` 后截图），见 §4.9；前端 html2canvas 仅作并排参考。

## 生成与校验

```powershell
# 仓库根目录
node scripts/ai-native/visual-samples/build_visual_samples.mjs
py scripts/ai-native/visual-samples/validate_visual_samples.py --out evidence/STUDIO-AI-24/samples-summary.json
```

- 重建截图需要本机 `%LOCALAPPDATA%\ms-playwright\chromium-*`（脚本自动定位，不安装依赖）；找不到浏览器 / 网络不可达时自动降级为确定性占位 SVG + `captureStatus=pending`，不伪造截图。
- 证据包：`evidence/STUDIO-AI-24/summary.json`（含 limitation / 未完成项说明）。

## 版本化

- `sampleSetVersion` / `fixtureSetVersion` 采用语义化版本；资产文件名带 `-v1` 版本后缀并在 `index.json` 记录 `assetSha256`、`assetBytes`、`assetDimensions`（PNG 校验 1440×900）。
- 新增/替换样本时必须同步更新 `index.json`（与 `counts`/`coverage`）并跑校验脚本（exit 0）后方可提交。
