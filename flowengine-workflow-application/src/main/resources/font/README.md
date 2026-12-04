# 流程图字体目录（不存放字体文件）

`flowengine-workflow-application` 运行时按以下顺序解析中文字体（见 `ChineseFontRegistrar`）：

1. 配置项 `flowengine.workflow.diagram.font-path`（绝对路径 / `file:` / `classpath:`）
2. 本目录下的任意 `.ttf` / `.otf` / `.ttc`
3. JVM 已注册的系统 CJK 字体族

**本仓库不包含任何字体文件**：原 `simhei.ttf`（中易黑体 SimHei）为商业字体，不可再分发，
已于 2026-12-04 移出版本库。字体文件同样被 `.gitignore` 排除，请勿再提交。

## 需要自带字体时

推荐使用 **OFL-1.1** 许可的开源字体（可随产品分发、可商用）：

| 字体 | 获取方式 | 文件名示例 |
| --- | --- | --- |
| 思源黑体 Source Han Sans SC | <https://github.com/adobe-fonts/source-han-sans/releases> | `SourceHanSansSC-Regular.otf` |
| Noto Sans SC | <https://github.com/notofonts/noto-cjk/releases> | `NotoSansSC-Regular.otf` |

放置方式（任选其一）：

- 把字体文件放到本目录，重新打包即可（`mvn -pl flowengine-server -am package`）；
- 生产环境更推荐外挂，不重新打包：

```bash
docker run -v /opt/fonts:/opt/fonts:ro \
  -e FLOWENGINE_WORKFLOW_DIAGRAM_FONT_PATH=/opt/fonts/SourceHanSansSC-Regular.otf \
  ddsoft-oa-service:6.0.0
```

镜像内已安装 `fonts-noto-cjk`，容器场景通常无需额外配置；若删掉了 Dockerfile 里那一层，
就按上面的环境变量方式注入，否则流程图中文会显示为方块（应用不会因此启动失败，只会打 WARN）。
