# STUDIO-AI-24 视觉样本构建与校验脚本

独立脚本，不接入全仓 gate（不修改 `spec_lint.py` / `package.json`）。

| 脚本 | 运行时 | 作用 |
| --- | --- | --- |
| `build_visual_samples.mjs` | Node + 前端仓库 `ddsoft-oa-web/node_modules/{esbuild,playwright}` + 本机 `%LOCALAPPDATA%\ms-playwright\chromium-*`（不安装依赖） | 读取 12 类页面原型 DSL → 确定性 HTML 渲染 → 1440×900 PNG 截图；生成 4 个自有 SVG 图表参考页截图；只读 GET 抓取 10 个公开/开源许可 URL 首屏截图（遵守 robots.txt）；写入 `spec/studio/visual-samples/{index.json,fixtures.json,assets/*}` 与 `evidence/STUDIO-AI-24/capture-report.json`。任何失败降级为确定性占位 SVG + `captureStatus=pending`。 |
| `add_url_samples_s1.mjs` | 同 `build_visual_samples.mjs`（复用其 URL 抓取口径，不重写既有样本/资产） | STUDIO-AI-24-S1 追加 2 个 kind=url 样本（`url-mui-text-field` / `url-chakra-table`）：只抓新资产并原子合并 `index.json`（既有 24 条原样保留）。`--capture` 仅抓图并写 `evidence/STUDIO-AI-24/s1-capture-raw.json`，`--merge` 仅用已抓取证据合并索引。 |
| `validate_visual_samples.py` | Python 3 标准库（Windows 用 `py`） | 校验样本数量/12 类原型覆盖/图表样本/URL 样本/字段完整性/许可来源非空/资产存在与 sha256 与 PNG 1440×900/占位不含外链脚本/PII 扫描/夹具完整性（1440×900、DPR 1、禁动画、字体策略、等待条件、§3.1.1 指标阈值）。输出 JSON 汇总（stdout + `--out`），通过 exit 0 否则 exit 1。 |

## 用法（仓库根目录）

```powershell
node scripts/ai-native/visual-samples/build_visual_samples.mjs
py scripts/ai-native/visual-samples/validate_visual_samples.py --out evidence/STUDIO-AI-24/samples-summary.json
```

可选参数：

- `build_visual_samples.mjs --skip-url`：跳过 URL 抓取（URL 样本落占位资产 + pending）；
- `build_visual_samples.mjs --force-placeholder`：全部样本落确定性占位 SVG + pending（无浏览器调试）；
- `build_visual_samples.mjs --evidence-dir <dir>`：指定构建报告目录（默认 `evidence/STUDIO-AI-24`）；
- 环境变量 `STUDIO_WEB_DIR` 可覆盖前端仓库路径（默认 `D:\dev\ddsoft-oa-web`）；`PLAYWRIGHT_CHROMIUM_EXECUTABLE` 可覆盖 Chromium 可执行文件路径。

## 口径

- 视口 1440×900、DPR 1、禁用动画/过渡、`document.fonts.ready` + 双 rAF + 固定 settle 延迟后截图（`fullPage=false`，首屏视口裁剪）；
- 指标与阈值来源：规划文档 §3.1.1（图/URL 复刻验收口径）、§4.9（视觉 diff 渲染口径）、§3.2；
- 受管资产在 `spec/studio/visual-samples/assets/`，文件名 `<sample-id>-v1.<png|svg>`，索引记录 sha256 / 字节数 / 尺寸。
