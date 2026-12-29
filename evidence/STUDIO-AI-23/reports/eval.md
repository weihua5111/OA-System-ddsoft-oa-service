# STUDIO-AI-23 视觉保真度评测报告（E-EVAL 视觉部分）

- 任务：`STUDIO-AI-23`｜脚本 `scripts/ai-native/eval_studio_ai23.py`（v1，sha256 `674110811c27ae98`）｜生成时间：2026-12-28T23:21:30+08:00
- 样本集：`spec/studio/visual-samples/index.json`（sampleSetVersion=1.0.0，26 样本：prototype 12 / chart 4 / url 10，sha256 `dde3ac6d3083ac73ba3657c0005fc7c6d3a83e9953a1ace30a5adf7e0026a744`）
- 状态：**PASS_WITH_LIMITATIONS**（gateVerdict=RESIDUAL_NOT_MET）｜§3.1.1 自动检查 12/12 通过｜契约阈值检查 15/18 通过｜存档渲染复算可复现 24/26

## 1. 数据来源（真实评测产物）

| 源 | 任务 | 阶段 | 生成时间 | 行数 | sha256 | 渲染 |
| --- | --- | --- | --- | --- | --- | --- |
| ai21-p2-regression | STUDIO-AI-21 | STUDIO-AI-21-P2-REGRESSION | 2026-12-28T01:57:08.578481500+08:00 | 16 | `62d54e224079a66e` | backend-playwright（Playwright 16/16，视口 1440x900@1x，禁动画 True） |
| ai22-r3 | STUDIO-AI-22 | STUDIO-AI-22 | 2026-12-28T02:15:34.081738+08:00 | 10 | `69ffce373db750a7` | backend-playwright（Playwright 10/10，视口 1440x900@1x，禁动画 True） |

## 2. 按类型聚合与阈值判定（vision-protocol fidelity.thresholds，未下调）

| 类型 | 样本 | 组件映射 | 文本 | 图表 | 区块结构 | SSIM(报告) | SSIM(存档复算) | 收敛率 | allPass |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| prototype | 12 | 97.96% | 96.16% | 100.00% | 95.14% | 85.92% | 85.92% | 83.33%（10/12） | 7 |
| chart | 4 | 100.00% | 100.00% | 100.00% | 87.05% | 84.64% | 84.64% | 100.00%（4/4） | 1 |
| url | 10 | 97.57% | 100.00% | 100.00% | 96.33% | 85.41% | 84.96% | 60.00%（6/10） | 5 |
| overall | 26 | 98.12% | 98.23% | 100.00% | 94.35% | 85.53% | 85.35% | 76.92%（20/26） | 13 |

### 契约阈值检查（18 项）

| 检查 | 实测 | 运算符 | 阈值 | 结果 |
| --- | --- | --- | --- | --- |
| prototype.componentMappingCoverage | 0.9796 | >= | 0.85 | PASS |
| prototype.textAccuracy | 0.9616 | >= | 0.95 | PASS |
| prototype.chartRecognition | 1.0000 | >= | 0.90 | PASS |
| prototype.blockStructureConsistency | 0.9514 | >= | 0.90 | PASS |
| prototype.ssim | 0.8592 | >= | 0.80 | PASS |
| prototype.diffConvergence | 0.8333 | >= | 0.85 | **FAIL** |
| chart.componentMappingCoverage | 1.0000 | >= | 0.85 | PASS |
| chart.textAccuracy | 1.0000 | >= | 0.95 | PASS |
| chart.chartRecognition | 1.0000 | >= | 0.90 | PASS |
| chart.blockStructureConsistency | 0.8705 | >= | 0.90 | **FAIL** |
| chart.ssim | 0.8464 | >= | 0.80 | PASS |
| chart.diffConvergence | 1.0000 | >= | 0.85 | PASS |
| url.componentMappingCoverage | 0.9757 | >= | 0.90 | PASS |
| url.textAccuracy | 1.0000 | >= | 0.98 | PASS |
| url.chartRecognition | 1.0000 | >= | 0.90 | PASS |
| url.blockStructureConsistency | 0.9633 | >= | 0.92 | PASS |
| url.ssim | 0.8541 | >= | 0.85 | PASS |
| url.diffConvergence | 0.6000 | >= | 0.90 | **FAIL** |
| artifact:prototype.ssimRecomputed | 0.8592 | >= | 0.80 | PASS |
| artifact:chart.ssimRecomputed | 0.8464 | >= | 0.80 | PASS |
| artifact:url.ssimRecomputed | 0.8496 | >= | 0.85 | **FAIL** |

## 3. §3.1.1 指标对照

**imageInputs**（prototype/chart，16 样本，allPass 8）

| 指标 | 实测 | 阈值 | 结果 |
| --- | --- | --- | --- |
| componentMappingCoverage | 98.47% | 0.85 | PASS |
| textAccuracy | 97.12% | 0.95 | PASS |
| chartRecognition | 100.00% | 0.90 | PASS |
| blockStructureConsistency | 93.12% | 0.90 | PASS |
| ssim | 85.60% | 0.80 | PASS |
| diffConvergence | 87.50% | 0.85 | PASS |

**urlInputs**（url，10 样本，allPass 5）

| 指标 | 实测 | 阈值 | 结果 |
| --- | --- | --- | --- |
| componentMappingCoverage | 97.57% | 0.90 | PASS |
| textAccuracy | 100.00% | 0.98 | PASS |
| chartRecognition | 100.00% | 0.90 | PASS |
| blockStructureConsistency | 96.33% | 0.92 | PASS |
| ssim | 85.41% | 0.85 | PASS |
| interactiveElementMapping | 100.00% | 0.90 | PASS |

- 人工验收 ≥85%：**NOT_MEASURED**（表：`evidence/STUDIO-AI-23/manual-review-form.md`）
- 生成页可预览/可应用/可回滚：REFERENCED（引用 evidence/P3-ACCEPTANCE/summary.json、ddsoft-oa-web:docs/ai-native/evidence/STUDIO-FE-09/summary.json）

## 4. 存档渲染 PNG 独立像素级复算

- 复算口径：numpy 灰度 SSIM（8×8 窗口，luma=0.299R+0.587G+0.114B，C1=(0.01*255)^2，C2=(0.03*255)^2）+ 像素差比例(|Δluma|>24) + 平均亮度差；与 VisionImageMetrics.java 同口径
- 复算样本 26/26；与 runner 报告值一致（容差 ssim≤0.002、pixelDiffRatio≤0.002、meanAbsLumaDiff≤0.05）24 个；不一致 2 个：url-mdn-form-reference、url-mui-text-field
  - `url-mdn-form-reference`：reportSsim=0.8086，存档复算 ssim=0.764019（delta=-0.044581），round0Ssim=0.8079（accepted=False）；pixelDiffRatio 0.0675→0.111323，meanAbs 9.5273→16.5555
  - `url-mui-text-field`：reportSsim=0.8162，存档复算 ssim=0.814978（delta=-0.001222），round0Ssim=0.815（accepted=False）；pixelDiffRatio 0.0667→0.067452，meanAbs 9.5174→10.3916

## 5. 失败样本归档与回归集

- 样本级失败（低于样本级阈值）：13/26；按指标计数：componentMappingCoverage=1、textAccuracy=2、blockStructureConsistency=7、ssim=6、diffConvergence=6
- 存档渲染复算不一致：2（url-mdn-form-reference、url-mui-text-field）
- 失败样本明细见 `evidence/STUDIO-AI-23/failure-samples.json`（13 条）；逐样本结果见 `evidence/STUDIO-AI-23/samples-results.json`；回归基线见 `evidence/STUDIO-AI-23/baseline.json`

## 6. 残留（如实登记，不降阈值）

- `prototype.diffConvergence`（contract_threshold）：vision-protocol fidelity.thresholds 契约阈值未达（未下调阈值、未改样本期望；如实登记）
- `chart.blockStructureConsistency`（contract_threshold）：vision-protocol fidelity.thresholds 契约阈值未达（未下调阈值、未改样本期望；如实登记）
- `url.diffConvergence`（contract_threshold）：vision-protocol fidelity.thresholds 契约阈值未达（未下调阈值、未改样本期望；如实登记）
- `artifact:url.ssimRecomputed`（artifact_integrity）：存档渲染 PNG 独立复算均值未达阈值（官方 runner 报告值见 thresholdChecks；不改官方口径、不降阈值）
- `artifact_mismatch:url-mdn-form-reference`（artifact_integrity）：存档渲染 PNG 独立复算与 runner 报告值不一致（超出容差）：diff 第 1 轮补丁 accepted=false（round0Ssim=0.8079，存档复算 ssim=0.764019，报告 ssim=0.8086）；疑似存档渲染图为被拒补丁轮而非接受态渲染；官方指标仍按 runner 报告值统计，同时保留存档复算值作独立性披露（不改口径/不降阈值）
- `artifact_mismatch:url-mui-text-field`（artifact_integrity）：存档渲染 PNG 独立复算与 runner 报告值不一致（超出容差）：diff 第 1 轮补丁 accepted=false（round0Ssim=0.815，存档复算 ssim=0.814978，报告 ssim=0.8162）；疑似存档渲染图为被拒补丁轮而非接受态渲染；官方指标仍按 runner 报告值统计，同时保留存档复算值作独立性披露（不改口径/不降阈值）
- `manual_acceptance`（not_measured）：需人工评审表（manual-review-form.md）；本执行器不替代人工评分（NOT_MEASURED）
- `per_sample_below_threshold`（per_sample）：存在样本级阈值未达的样本（聚合口径见 aggregates；未改阈值/未剔除样本）

## 7. 局限

- 本评测（AI-23）消费 AI-21 P2 回归与 AI-22 R3 的真实评测产物（真实 Playwright 草稿渲染截图 + 真实 VLM/视觉管线生成的 UI Document 与指标），并对其参考图/渲染图做独立像素级复算；不重新调用模型生成页面、不重新启动浏览器抓取 URL（重跑真实生成需 AI-21/22 的 Java runner 与模型/网络）。
- CSV 存档渲染图可复现性：26 样本中 24 个存档渲染 PNG 复算 SSIM 与 runner 报告值一致（容差 ≤0.002）；2 个 URL 样本（url-mdn-form-reference、url-mui-text-field）不一致——diff 第 1 轮补丁 accepted=false，存档 PNG 疑似为被拒补丁轮渲染而非接受态渲染；官方指标仍用 runner 报告值，同时披露存档复算值（URL 平均 SSIM 0.8542 报告值 vs 0.8496 存档复算）。
- URL diffConvergence 0.60 低于 vision-protocol 契约阈值 0.90（§3.1.1 URL 行未列收敛项；AI-22 R3 遗留转 AI-23）；未降阈值，如实登记。
- 13/26 样本存在样本级阈值未达（8 proto/chart + 5 url），聚合口径（§3.1.1 两种输入形态 16/10 样本）全部达标；样本级 allPassCount 13/26，失败样本已归档 failure-samples.json 作为回归集。
- 按类型（prototype/chart/url）分别套用 vision-protocol 阈值时另有 2 项细则未达：prototype.diffConvergence=10/12=0.8333<0.85、chart.blockStructureConsistency=0.8705<0.90（§3.1.1 图片输入形态按 16 样本合并口径 14/16=0.875 与 0.9312 达标；两项均已进入残留、未降阈值）。
- URL 平均 SSIM 由逐样本 4 位小数值求均得 0.85415（AI-22 汇总记 0.8542，属舍入表示差；二者均 ≥0.85）；存档渲染 PNG 独立复算均值为 0.84957（低于 0.85，见 artifactIntegrity）。
- 人工验收≥85% 未执行（NOT_MEASURED，需人工评审表）；预览/应用/回滚引用 P3/FE-09 证据，不在本执行器重复执行。
- prototype/chart 参考图为原型 DSL 确定性 HTML/CSS 渲染器产物（非 Studio 运行时 Naive UI/ECharts 像素基线）；URL 参考为公网 live 页面截图，内容可能随时间漂移；外部图片/图标按策略占位影响 SSIM。

## 8. 复现

```
py -3 scripts/ai-native/eval_studio_ai23.py --live     # 重新生成全部证据
py -3 scripts/ai-native/eval_studio_ai23.py --verify   # CI 确定性门禁（不调用模型/浏览器/网络）
```

Python 3.14.10；numpy=2.5.5；Pillow=13.0.0；耗时 4.286s。
