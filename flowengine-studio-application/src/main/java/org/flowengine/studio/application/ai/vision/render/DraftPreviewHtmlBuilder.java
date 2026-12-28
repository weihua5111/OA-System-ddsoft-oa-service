package org.flowengine.studio.application.ai.vision.render;

import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP3：把未落库的 UI Document 节点渲染为确定性只读预览 HTML。
 * <p>
 * 约束：纯静态 HTML + 内联 CSS，仅用于后端 Playwright 截图（一次性 token 短时可见）；
 * 不包含脚本、外链资源或用户可控的 HTML 片段（所有文本/属性均转义），并内嵌固定视口尺寸与禁动画 CSS。
 */
@Component
public class DraftPreviewHtmlBuilder {

    public static final String ANTI_ANIMATION_CSS =
            "*,*::before,*::after{animation:none!important;transition:none!important;"
                    + "animation-duration:0s!important;animation-delay:0s!important;"
                    + "transition-duration:0s!important;transition-delay:0s!important;"
                    + "scroll-behavior:auto!important;caret-color:transparent!important}";

    private static final String[] CHART_PALETTE = {
            "#1677ff", "#52c41a", "#faad14", "#eb2f96", "#722ed1", "#13c2c2"
    };
    private static final double[] CHART_PATTERN = {0.42, 0.68, 0.55, 0.82, 0.61, 0.74, 0.35};

    public String build(List<AiGeneratedNode> nodes, VisionViewport viewport) {
        VisionViewport vp = viewport == null ? VisionViewport.desktop() : viewport;
        StringBuilder body = new StringBuilder();
        if (nodes != null) {
            // 20261227-chenweihua STOP-STUDIO-AI-22 R2：预览为绝对定位纯 DOM 图层，文档顺序即层叠顺序。
            // DOM 抓取页的区块/容器（可能覆盖整栏背景）可能排在其它区块文本之后，直接按原顺序会遮住文字；
            // 这里先画背景/容器类节点（按面积从大到小），再画文本/控件/叶子节点（保持原阅读序），
            // 与真实页面「背景在下、文字在上」的绘制顺序一致。
            List<AiGeneratedNode> back = new ArrayList<>();
            List<AiGeneratedNode> front = new ArrayList<>();
            List<AiGeneratedNode> overlay = new ArrayList<>();
            for (AiGeneratedNode node : nodes) {
                if (node == null) {
                    continue;
                }
                if (isOverlay(node)) {
                    overlay.add(node);
                } else if (isBackdropType(node.type())) {
                    back.add(node);
                } else {
                    front.add(node);
                }
            }
            back.sort((a, b) -> Double.compare(area(b), area(a)));
            for (AiGeneratedNode node : back) {
                body.append(nodeHtml(node));
            }
            for (AiGeneratedNode node : front) {
                body.append(nodeHtml(node));
            }
            // 20261227-chenweihua STOP-STUDIO-AI-22 R2：fixed/sticky 浮层（Cookie 提示/吸顶页头/吸顶侧栏等）最后绘制，
            // 并按抓取 DOM 序号（dom-N）排序，使浮层内部"背景容器 → 内容"及覆盖关系与真实 DOM 绘制顺序一致
            overlay.sort((a, b) -> Integer.compare(idOrder(a), idOrder(b)));
            for (AiGeneratedNode node : overlay) {
                body.append(nodeHtml(node));
            }
        }
        return "<!DOCTYPE html>\n<html lang=\"zh-CN\">\n<head>\n<meta charset=\"utf-8\">\n"
                + "<meta name=\"viewport\" content=\"width=" + vp.width() + ", initial-scale=1\">\n"
                + "<title>Studio Draft Preview</title>\n<style>\n"
                + ANTI_ANIMATION_CSS + "\n"
                + "html,body{margin:0;padding:0;width:" + vp.width() + "px;height:" + vp.height() + "px;"
                + "overflow:hidden;background:#ffffff;font-family:system-ui,-apple-system,'Segoe UI',Roboto,'Helvetica Neue',Arial,'Microsoft YaHei',sans-serif;}"
                + "#root{position:relative;width:" + vp.width() + "px;height:" + vp.height() + "px;overflow:hidden;background:#ffffff;}"
                + ".n{position:absolute;box-sizing:border-box;overflow:hidden;}\n"
                + ".txt{display:flex;align-items:center;white-space:pre-wrap;word-break:break-word;line-height:1.25;}\n"
                + ".btn{display:flex;align-items:center;justify-content:center;background:#1677ff;color:#fff;"
                + "border-radius:6px;font-size:14px;font-weight:500;}\n"
                + ".field{display:flex;align-items:center;background:#fff;border:1px solid #d9d9d9;border-radius:6px;"
                + "padding:0 12px;color:#8c8c8c;font-size:14px;}\n"
                + ".card{background:#fff;border:1px solid #e5e7eb;border-radius:8px;box-shadow:0 1px 2px rgba(0,0,0,0.04);}\n"
                + ".card-title{position:absolute;left:16px;top:12px;font-size:15px;font-weight:600;color:#1f2937;}\n"
                + ".surface{background:#fff;}\n"
                + ".tag{display:flex;align-items:center;justify-content:center;background:#e6f4ff;color:#1677ff;"
                + "border-radius:4px;font-size:12px;}\n"
                + ".stat{background:#fff;border:1px solid #e5e7eb;border-radius:8px;padding:10px 14px;}\n"
                + ".stat .lbl{font-size:12px;color:#6b7280;}\n"
                + ".stat .val{font-size:24px;font-weight:600;color:#111827;margin-top:4px;}\n"
                + ".pgh{background:#fff;border-bottom:1px solid #e5e7eb;display:flex;align-items:center;"
                + "padding:0 24px;font-size:18px;font-weight:600;color:#111827;}\n"
                + ".menu{background:#001529;color:#e5e7eb;}\n"
                + ".menu-i{height:36px;line-height:36px;padding:0 20px;font-size:13px;border-left:3px solid transparent;}\n"
                + ".menu-i.on{background:#1677ff;color:#fff;border-left-color:#69b1ff;}\n"
                + ".tbl{background:#fff;border:1px solid #e5e7eb;background-image:"
                + "repeating-linear-gradient(to bottom,#fafafa 0,#fafafa 36px,#fff 36px,#fff 37px,#eef0f3 37px,#eef0f3 38px);}\n"
                + ".tbl-head{height:36px;background:#fafafa;border-bottom:1px solid #e5e7eb;display:flex;align-items:center;"
                + "padding:0 12px;font-size:13px;color:#4b5563;font-weight:600;}\n"
                + ".chartbox{background:#fff;border:1px solid #e5e7eb;}\n"
                + ".ph{background:#e5e7eb;border:1px solid #d1d5db;display:flex;align-items:center;justify-content:center;"
                + "color:#6b7280;font-size:12px;}\n"
                + ".av{border-radius:50%;background:#dbeafe;color:#1d4ed8;display:flex;align-items:center;"
                + "justify-content:center;font-weight:600;}\n"
                + ".div{border-top:1px solid #e5e7eb;}\n"
                + ".prog{background:#f0f0f0;border-radius:6px;overflow:hidden;}\n"
                + ".prog>i{display:block;height:100%;width:60%;background:#1677ff;}\n"
                + ".ctl{display:flex;align-items:center;gap:6px;font-size:13px;color:#374151;}\n"
                + ".ctl>b{display:inline-block;width:14px;height:14px;border:1px solid #9ca3af;border-radius:2px;background:#fff;}\n"
                + "</style>\n</head>\n<body>\n<div id=\"root\">\n"
                + body
                + "</div>\n</body>\n</html>\n";
    }

    private String nodeHtml(AiGeneratedNode node) {
        String type = node.type() == null ? "" : node.type();
        String box = "left:" + fmt(node.left()) + "px;top:" + fmt(node.top()) + "px;width:" + fmt(node.width())
                + "px;height:" + fmt(node.height()) + "px;";
        String styleExtra = baseStyle(node);
        String text = textOf(node);
        String content = escapeHtml(text);
        String cls;
        String inner = "";
        String extraCss = "";
        switch (type) {
            case "text" -> {
                if (isDomCapture(node)) {
                    // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 文本按捕获字号/行高/文字起点与单行/多行规则绘制
                    cls = "n";
                    extraCss = domTextCss(node);
                } else {
                    cls = "n txt";
                    extraCss = "color:" + colorOf(node, "#1f2937") + ";"
                            + "font-size:" + fontSizeOf(node, node.height()) + "px;"
                            + "font-weight:" + fontWeightOf(node) + ";"
                            + "text-align:" + textAlignOf(node) + ";"
                            + "justify-content:" + justifyForAlign(node) + ";"
                            + lineHeightCss(node);
                }
                inner = content;
            }
            case "button" -> {
                cls = "n btn";
                if (isDomCapture(node)) {
                    // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 按钮按捕获样式渲染（捕获底色/文字色），
                    // 透明底按钮不再被画成实心蓝块；小尺寸图标按钮不铺 aria-label 长文本
                    String fill = fillColor(node);
                    String color = colorOf(node, "#1f2937");
                    extraCss = "z-index:3;background:" + (fill == null ? "transparent" : fill) + ";"
                            + "color:" + color + ";"
                            + "font-size:" + Math.min(18, fontSizeOf(node, node.height())) + "px;"
                            + "font-weight:" + fontWeightOf(node) + ";"
                            + "border-radius:4px;";
                    if (node.width() <= 44d && node.height() <= 44d) {
                        inner = "";
                    } else {
                        inner = content;
                    }
                } else {
                    fillCss(node, "#1677ff", true);
                    inner = content.isEmpty() ? "按钮" : content;
                }
            }
            case "input", "textarea", "date", "select" -> {
                cls = "n field";
                String placeholder = placeholderOf(node);
                if (isDomCapture(node)) {
                    // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 表单控件按捕获色渲染；无自身底色时按浅色输入框
                    // （白底细边框）绘制，并提高层叠优先级（吸顶筛选框等需盖住其下方滚动的侧栏条目）
                    String fill = fillColor(node);
                    String radius = (node.height() <= 40d && node.width() >= 180d) ? "16px" : "6px";
                    extraCss = "z-index:3;background:" + (fill == null ? "#ffffff" : fill) + ";"
                            + "color:" + colorOf(node, "#6b7280") + ";"
                            + "font-size:" + Math.min(18, fontSizeOf(node, node.height())) + "px;"
                            + "border:" + (fill == null ? "1px solid #d0d5dd" : "1px solid rgba(0,0,0,0.12)") + ";"
                            + "border-radius:" + radius + ";";
                    if (type.equals("textarea")) {
                        extraCss += "align-items:flex-start;padding-top:8px;";
                    }
                    if (node.width() <= 44d && node.height() <= 44d) {
                        inner = "";
                    } else {
                        inner = escapeHtml(truncate(placeholder, 48));
                    }
                } else {
                    inner = escapeHtml(placeholder);
                }
            }
            case "card" -> {
                cls = "n card";
                String title = stringProp(node, "title");
                if (!title.isBlank()) {
                    inner = "<div class=\"card-title\">" + escapeHtml(truncate(title, 60)) + "</div>";
                }
            }
            case "frame" -> {
                cls = "n surface";
            }
            case "flex", "grid", "split", "space" -> {
                cls = "n";
            }
            case "table" -> {
                cls = "n tbl";
                if (isDomCapture(node)) {
                    // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 表格只画自身底色，表头/表体单元格（含斑马纹底色）
                    // 由抓取到的 th/td text 节点按真实几何精确叠加；不再叠加固定 36px 表头带与占位表格线
                    cls = "n";
                    extraCss = "background-image:none;";
                    inner = "";
                } else {
                    String header = stringProp(node, "title");
                    inner = "<div class=\"tbl-head\">" + escapeHtml(header.isBlank() ? (text.isBlank() ? "数据表格" : truncate(text, 40)) : header) + "</div>";
                }
            }
            case "chart" -> {
                cls = "n chartbox";
                inner = chartSvg(node);
            }
            case "codeBlock" -> {
                cls = "n";
                String code = stringProp(node, "code");
                if (code.isBlank()) {
                    code = text;
                }
                String fill = fillColor(node);
                String fg = colorOf(node, fill != null ? "#e5e7eb" : "#1f2937");
                // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 代码块保留多行（pre-wrap），
                // 无自身底色时透明（由外层编辑器卡片提供深色底），行高优先取捕获值
                String bg = fill != null ? fill : (isDomCapture(node) ? "transparent" : "#f6f8fa");
                String lhCss = lineHeightCss(node);
                if (lhCss.isBlank()) {
                    lhCss = "line-height:1.55;";
                }
                extraCss = "background:" + bg + ";color:" + fg + ";"
                        + "font-family:ui-monospace,SFMono-Regular,Consolas,'Liberation Mono',monospace;"
                        + "font-size:" + Math.min(16, fontSizeOf(node, node.height())) + "px;" + lhCss
                        + "padding:10px 14px;white-space:pre-wrap;word-break:break-word;overflow:hidden;border-radius:4px;";
                inner = escapeHtml(truncate(code, 1600));
            }
            case "breadcrumb" -> {
                cls = "n";
                if (isDomCapture(node)) {
                    extraCss = "display:flex;align-items:center;font-size:13px;color:#6b7280;padding:0 6px;";
                    inner = escapeHtml(text.isBlank() ? joinStrings(node, "items", " ") : text);
                } else {
                    extraCss = "display:flex;align-items:center;font-size:13px;color:#6b7280;padding:0 6px;"
                            + "border:1px solid #e5e7eb;border-radius:4px;";
                    String joined = joinStrings(node, "items", " / ");
                    inner = escapeHtml(joined.isBlank() ? "首页 / 组件 / 面包屑" : joined);
                }
            }
            case "pagination" -> {
                cls = "n";
                if (isDomCapture(node)) {
                    inner = "";
                } else {
                    extraCss = "display:flex;align-items:center;justify-content:center;gap:6px;font-size:12px;color:#4b5563;";
                    inner = "‹  1  2  3  ›";
                }
            }
            case "biz-calendar" -> {
                cls = "n";
                extraCss = "background:#ffffff;border:1px solid #e5e7eb;border-radius:8px;";
                inner = "";
            }
            case "icon" -> {
                cls = "n";
                inner = "";
            }
            case "image" -> {
                cls = "n ph";
                inner = text.isBlank() ? "▣ 图片" : escapeHtml(truncate(text, 24));
            }
            case "avatar" -> {
                cls = "n av";
                inner = content.isEmpty() ? "用" : escapeHtml(content.substring(0, Math.min(1, content.length())));
            }
            case "tag", "badge" -> {
                cls = "n tag";
                inner = content;
            }
            case "statistic" -> {
                cls = "n stat";
                String label = stringProp(node, "label");
                String value = stringProp(node, "value");
                if (value.isBlank()) {
                    value = text;
                }
                inner = "<div class=\"lbl\">" + escapeHtml(truncate(label.isBlank() ? "" : label, 30))
                        + "</div><div class=\"val\">" + escapeHtml(truncate(value.isBlank() ? "-" : value, 24)) + "</div>";
            }
            case "pageHeader" -> {
                if (isDomCapture(node)) {
                    // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 页头只画捕获底色（真实 logo/导航由各自节点绘制），
                    // 不叠加推断标题文字造成与导航/面包屑重叠
                    cls = "n";
                    String fill = fillColor(node);
                    extraCss = "background:" + (fill == null ? "transparent" : fill) + ";border:none;padding:0;";
                    inner = "";
                } else {
                    cls = "n pgh";
                    String title = stringProp(node, "title");
                    inner = escapeHtml(title.isBlank() ? text : title);
                }
            }
            case "menu" -> {
                cls = "n menu";
                if (isDomCapture(node)) {
                    // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 侧栏/导航只画捕获底色，
                    // 不叠加默认中文菜单项与蓝色高亮条（真实导航文本/链接节点已在文本层渲染）
                    String fill = fillColor(node);
                    extraCss = "background:" + (fill == null ? "transparent" : fill) + ";";
                    inner = "";
                } else {
                    StringBuilder items = new StringBuilder();
                    String label = text.isBlank() ? "导航菜单" : truncate(text, 12);
                    String[] defaults = {"工作台", "业务管理", "数据报表", "系统设置"};
                    for (int i = 0; i < defaults.length; i++) {
                        items.append("<div class=\"menu-i").append(i == 0 ? " on" : "").append("\">")
                                .append(escapeHtml(i == 0 && !label.isBlank() ? label : defaults[i]))
                                .append("</div>");
                    }
                    inner = items.toString();
                }
            }
            case "tabs" -> {
                cls = "n";
                if (isDomCapture(node)) {
                    extraCss = "display:flex;align-items:center;gap:24px;border-bottom:1px solid #e5e7eb;"
                            + "padding:0 12px;font-size:14px;color:#4b5563;font-weight:500;";
                    inner = content;
                } else {
                    extraCss = "display:flex;align-items:center;gap:24px;border-bottom:1px solid #e5e7eb;"
                            + "padding:0 12px;font-size:14px;color:#1677ff;font-weight:500;";
                    inner = content.isEmpty() ? "选项卡" : content;
                }
            }
            case "divider" -> {
                cls = "n div";
                extraCss = "display:flex;align-items:center;justify-content:center;color:#9ca3af;font-size:12px;";
                inner = content;
            }
            case "progress" -> {
                cls = "n prog";
                inner = "<i></i>";
            }
            case "checkbox", "radio", "switch" -> {
                cls = "n ctl";
                inner = "<b></b>" + content;
            }
            case "alert" -> {
                cls = "n";
                if (isDomCapture(node)) {
                    String fill = fillColor(node);
                    extraCss = "background:" + (fill == null ? "transparent" : fill) + ";"
                            + "color:" + colorOf(node, "#1e40af") + ";border-radius:6px;display:flex;"
                            + "align-items:center;padding:0 12px;font-size:13px;";
                    inner = content;
                } else {
                    extraCss = "background:#e6f4ff;border:1px solid #91caff;border-radius:6px;display:flex;"
                            + "align-items:center;padding:0 12px;font-size:13px;color:#1e40af;";
                    inner = content.isEmpty() ? escapeHtml(stringProp(node, "title")) : content;
                }
            }
            default -> {
                cls = "n";
                if (isDomCapture(node)) {
                    // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 抓取的其它语义节点（链接等）不画灰框/类型占位文字，
                    // 按捕获字号/行高/文字起点绘制真实文本
                    extraCss = content.isEmpty() ? "" : domTextCss(node);
                    inner = content;
                } else {
                    extraCss = "background:rgba(255,255,255,0.6);border:1px solid #e5e7eb;border-radius:4px;"
                            + "display:flex;align-items:center;justify-content:center;font-size:12px;color:#6b7280;";
                    inner = content.isEmpty() ? escapeHtml(type) : content;
                }
            }
        }
        return "<div class=\"" + cls + "\" style=\"" + box + styleExtra + extraCss + "\">" + inner + "</div>\n";
    }

    private String chartSvg(AiGeneratedNode node) {
        String chartType = stringProp(node, "chartType");
        if (chartType.isBlank()) {
            chartType = "line";
        }
        String title = stringProp(node, "title");
        int w = (int) Math.max(80, Math.round(node.width()));
        int h = (int) Math.max(60, Math.round(node.height()));
        StringBuilder svg = new StringBuilder();
        svg.append("<svg width=\"").append(w).append("\" height=\"").append(h)
                .append("\" viewBox=\"0 0 ").append(w).append(" ").append(h)
                .append("\" xmlns=\"http://www.w3.org/2000/svg\" style=\"display:block;position:absolute;left:0;top:0;\">");
        // 20261227-chenweihua STOP-STUDIO-AI-22 R2：使用页面真实数值（ECharts/Chart.js 捕获）绘图；无真实数据时回退固定模式
        double[] values = chartValues(node);
        boolean hasData = values != null && values.length >= 2;
        double lineMin = Double.MAX_VALUE;
        double lineMax = -Double.MAX_VALUE;
        for (double v : values == null ? new double[0] : values) {
            lineMin = Math.min(lineMin, v);
            lineMax = Math.max(lineMax, v);
        }
        if (!hasData || lineMax <= lineMin) {
            lineMin = 0d;
            lineMax = 1d;
            hasData = false;
        }
        boolean big = w >= 600;
        double axisLo = lineMin;
        double axisHi = lineMax;
        int gridCount = big ? 7 : 4;
        if (hasData) {
            double[] nice = niceBounds(lineMin, lineMax);
            axisLo = nice[0];
            axisHi = nice[1];
            double step = nice[2];
            if (step > 0) {
                gridCount = Math.max(2, Math.min(10, (int) Math.round((axisHi - axisLo) / step)));
            }
        }
        double lineRange = Math.max(1e-9, axisHi - axisLo);
        double barBase = hasData ? Math.min(0d, axisLo) : 0d;
        double barRange = Math.max(1e-9, axisHi - barBase);
        int padTop = title.isBlank() ? (big ? 18 : 24) : 38;
        int padLeft = big ? 48 : 36;
        int padRight = big ? 26 : 16;
        int padBottom = big ? 32 : 24;
        int plotW = Math.max(20, w - padLeft - padRight);
        int plotH = Math.max(20, h - padTop - padBottom);
        svg.append("<rect x=\"0\" y=\"0\" width=\"").append(w).append("\" height=\"").append(h).append("\" fill=\"#fff\"/>");
        if (!title.isBlank()) {
            svg.append("<text x=\"").append(w / 2).append("\" y=\"20\" text-anchor=\"middle\" font-size=\"14\" "
                    + "font-weight=\"600\" fill=\"#1f2937\">").append(escapeXml(truncate(title, 30))).append("</text>");
        }
        List<String> cats = stringListProp(node, "categories");
        // 网格线（横向按刻度，真实数据时与纵向类目网格线一起绘制）
        for (int i = 0; i <= gridCount; i++) {
            int y = padTop + (int) Math.round(plotH * i / (double) gridCount);
            svg.append("<line x1=\"").append(padLeft).append("\" y1=\"").append(y).append("\" x2=\"")
                    .append(padLeft + plotW).append("\" y2=\"").append(y)
                    .append("\" stroke=\"#e5e7eb\" stroke-width=\"1\"/>");
        }
        if (hasData && !cats.isEmpty() && plotW > 120 && values.length <= 12) {
            int count = values.length;
            for (int i = 0; i < count; i++) {
                double x = padLeft + plotW * i / (double) Math.max(1, count - 1);
                svg.append("<line x1=\"").append(fmt(x)).append("\" y1=\"").append(padTop).append("\" x2=\"")
                        .append(fmt(x)).append("\" y2=\"").append(padTop + plotH)
                        .append("\" stroke=\"#e5e7eb\" stroke-width=\"1\"/>");
            }
        }
        svg.append("<line x1=\"").append(padLeft).append("\" y1=\"").append(padTop + plotH).append("\" x2=\"")
                .append(padLeft + plotW).append("\" y2=\"").append(padTop + plotH)
                .append("\" stroke=\"#d1d5db\" stroke-width=\"1\"/>");
        if (hasData) {
            // Y 轴刻度标签（真实数值范围，全部刻度输出；大数值带千分位）
            for (int i = 0; i <= gridCount; i++) {
                double tick = axisHi - (axisHi - axisLo) * i / (double) gridCount;
                int y = padTop + (int) Math.round(plotH * i / (double) gridCount) + 3;
                svg.append("<text x=\"").append(padLeft - 6).append("\" y=\"").append(y)
                        .append("\" text-anchor=\"end\" font-size=\"").append(big ? 10 : 9)
                        .append("\" fill=\"#6b7280\">").append(escapeXml(tickLabel(tick))).append("</text>");
            }
            // X 轴类目标签（宽图且类目不多时全部输出，否则抽样 4 个）
            int count = values.length;
            boolean allCats = count <= 8 && plotW >= 300;
            int ticks = allCats ? count : Math.min(4, count);
            for (int t = 0; t < ticks; t++) {
                int idx = allCats ? t : (ticks == 1 ? 0 : (int) Math.round((double) t * (count - 1) / (ticks - 1)));
                String label = idx < cats.size() ? cats.get(idx) : "";
                if (label == null || label.isBlank()) {
                    continue;
                }
                double x = padLeft + plotW * idx / (double) Math.max(1, count - 1);
                svg.append("<text x=\"").append(fmt(x)).append("\" y=\"").append(padTop + plotH + 15)
                        .append("\" text-anchor=\"middle\" font-size=\"").append(big ? 11 : 9)
                        .append("\" fill=\"#6b7280\">")
                        .append(escapeXml(truncate(label, 12))).append("</text>");
            }
        }
        switch (chartType) {
            case "pie" -> {
                int cx = padLeft + plotW / 2;
                int cy = padTop + plotH / 2;
                int r = Math.max(16, Math.min(plotW, plotH) / 2 - 6);
                double[] pieValues = hasData ? values : CHART_PATTERN;
                double pieTotal = 0d;
                for (double v : pieValues) {
                    pieTotal += Math.max(0d, v);
                }
                if (pieTotal <= 0d) {
                    pieTotal = 1d;
                }
                double start = -Math.PI / 2;
                for (int i = 0; i < Math.min(pieValues.length, 6); i++) {
                    double span = Math.max(0d, pieValues[i]) / pieTotal;
                    double end = start + span * Math.PI * 2;
                    double x1 = cx + r * Math.cos(start);
                    double y1 = cy + r * Math.sin(start);
                    double x2 = cx + r * Math.cos(end);
                    double y2 = cy + r * Math.sin(end);
                    int large = span > 0.5 ? 1 : 0;
                    svg.append("<path d=\"M ").append(cx).append(" ").append(cy).append(" L ")
                            .append(fmt(x1)).append(" ").append(fmt(y1)).append(" A ").append(r).append(" ")
                            .append(r).append(" 0 ").append(large).append(" 1 ").append(fmt(x2)).append(" ")
                            .append(fmt(y2)).append(" Z\" fill=\"").append(CHART_PALETTE[i % CHART_PALETTE.length])
                            .append("\" stroke=\"#fff\" stroke-width=\"2\"/>");
                    start = end;
                }
            }
            case "bar", "column" -> {
                double[] barValues = hasData ? values : CHART_PATTERN;
                int count = barValues.length;
                double slot = (double) plotW / count;
                double barW = Math.max(3, slot * 0.55);
                for (int i = 0; i < count; i++) {
                    double ratio = hasData ? (barValues[i] - barBase) / barRange : barValues[i];
                    ratio = Math.max(0.02, Math.min(1, ratio));
                    double bh = plotH * ratio;
                    double x = padLeft + slot * i + (slot - barW) / 2;
                    double y = padTop + plotH - bh;
                    svg.append("<rect x=\"").append(fmt(x)).append("\" y=\"").append(fmt(y))
                            .append("\" width=\"").append(fmt(barW)).append("\" height=\"").append(fmt(bh))
                            .append("\" fill=\"").append(CHART_PALETTE[0]).append("\" rx=\"2\"/>");
                }
            }
            case "area" -> {
                StringBuilder pts = new StringBuilder();
                StringBuilder area = new StringBuilder();
                double[] areaValues = hasData ? values : CHART_PATTERN;
                int count = areaValues.length;
                for (int i = 0; i < count; i++) {
                    double x = padLeft + plotW * i / (double) Math.max(1, count - 1);
                    double ratio = hasData ? (areaValues[i] - axisLo) / lineRange : areaValues[i];
                    ratio = Math.max(0.02, Math.min(1, ratio));
                    double y = padTop + plotH - plotH * ratio;
                    pts.append(fmt(x)).append(",").append(fmt(y)).append(" ");
                    if (i == 0) {
                        area.append("M ").append(fmt(x)).append(" ").append(fmt(padTop + plotH)).append(" L ");
                    }
                    area.append(fmt(x)).append(" ").append(fmt(y)).append(" ");
                }
                area.append("L ").append(padLeft + plotW).append(" ").append(padTop + plotH).append(" Z");
                svg.append("<path d=\"").append(area).append("\" fill=\"").append(CHART_PALETTE[0])
                        .append("\" fill-opacity=\"0.18\"/>");
                svg.append("<polyline points=\"").append(pts).append("\" fill=\"none\" stroke=\"")
                        .append(CHART_PALETTE[0]).append("\" stroke-width=\"2\"/>");
            }
            case "radar" -> {
                int cx = padLeft + plotW / 2;
                int cy = padTop + plotH / 2;
                int r = Math.max(14, Math.min(plotW, plotH) / 2 - 8);
                for (int ring = 1; ring <= 3; ring++) {
                    svg.append(polygon(cx, cy, (int) Math.round(r * ring / 3.0), "#eef0f3", "none", 1));
                }
                svg.append(polygon(cx, cy, (int) Math.round(r * 0.72), CHART_PALETTE[0], CHART_PALETTE[0], 2));
            }
            case "gauge" -> {
                int cx = padLeft + plotW / 2;
                int cy = padTop + plotH / 2 + 10;
                int r = Math.max(16, Math.min(plotW / 2, plotH) - 10);
                svg.append("<path d=\"M ").append(cx - r).append(" ").append(cy).append(" A ").append(r).append(" ")
                        .append(r).append(" 0 0 1 ").append(cx + r).append(" ").append(cy)
                        .append("\" fill=\"none\" stroke=\"#e5e7eb\" stroke-width=\"12\"/>");
                double angle = Math.PI * 0.62;
                double ex = cx + r * Math.cos(Math.PI - angle);
                double ey = cy - r * Math.sin(Math.PI - angle);
                svg.append("<path d=\"M ").append(cx - r).append(" ").append(cy).append(" A ").append(r).append(" ")
                        .append(r).append(" 0 0 1 ").append(fmt(ex)).append(" ").append(fmt(ey))
                        .append("\" fill=\"none\" stroke=\"").append(CHART_PALETTE[0])
                        .append("\" stroke-width=\"12\"/>");
            }
            case "scatter" -> {
                for (int i = 0; i < 12; i++) {
                    double x = padLeft + plotW * ((i * 37 % 100) / 100.0);
                    double y = padTop + plotH * (1 - (i * 53 % 90 + 10) / 100.0);
                    svg.append("<circle cx=\"").append(fmt(x)).append("\" cy=\"").append(fmt(y))
                            .append("\" r=\"4\" fill=\"").append(CHART_PALETTE[i % CHART_PALETTE.length]).append("\"/>");
                }
            }
            default -> {
                StringBuilder pts = new StringBuilder();
                double[] lineValues = hasData ? values : CHART_PATTERN;
                int count = lineValues.length;
                for (int i = 0; i < count; i++) {
                    double x = padLeft + plotW * i / (double) Math.max(1, count - 1);
                    double ratio = hasData ? (lineValues[i] - axisLo) / lineRange : lineValues[i];
                    ratio = Math.max(0.02, Math.min(1, ratio));
                    double y = padTop + plotH - plotH * ratio;
                    pts.append(fmt(x)).append(",").append(fmt(y));
                    if (i < count - 1) {
                        pts.append(" ");
                    }
                    svg.append("<circle cx=\"").append(fmt(x)).append("\" cy=\"").append(fmt(y))
                            .append("\" r=\"").append(big ? 4 : 3).append("\" fill=\"")
                            .append(CHART_PALETTE[0]).append("\"/>");
                }
                svg.append("<polyline points=\"").append(pts).append("\" fill=\"none\" stroke=\"")
                        .append(CHART_PALETTE[0]).append("\" stroke-width=\"").append(big ? 4 : 2).append("\"/>");
            }
        }
        svg.append("</svg>");
        return svg.toString();
    }

    /** 20261227-chenweihua STOP-STUDIO-AI-22 R2：背景/容器类节点（先绘制，位于文字层之下）。 */
    private static boolean isBackdropType(String type) {
        if (type == null) {
            return false;
        }
        return switch (type) {
            case "frame", "flex", "grid", "split", "space", "card", "menu", "table", "chart", "codeBlock",
                 "tabs", "alert", "statistic", "biz-calendar", "pageHeader", "image", "avatar", "timeline",
                 "tree", "steps", "descriptions", "list", "progress", "pagination", "breadcrumb", "divider" -> true;
            default -> false;
        };
    }

    private static double area(AiGeneratedNode node) {
        return Math.max(0d, node.width()) * Math.max(0d, node.height());
    }

    private static boolean isDomCapture(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        return style != null && Boolean.TRUE.equals(style.get("domCapture"));
    }

    /** 20261227-chenweihua STOP-STUDIO-AI-22 R2：fixed/sticky 浮层节点（最后绘制）。 */
    private static boolean isOverlay(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        return style != null && Boolean.TRUE.equals(style.get("overlay"));
    }

    /**
     * 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 文本节点样式 —— 按捕获文字起点（内边距/图标占位）定位，
     * 单行文本 nowrap 截断（避免折行覆盖相邻行），多行文本保留换行折行，行高优先用捕获值。
     */
    private static String domTextCss(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        double insetLeft = numOf(style, "textInsetLeft", 0d, 0d, 400d);
        double insetTop = numOf(style, "textInsetTop", 0d, 0d, 240d);
        int fontSize = fontSizeOf(node, node.height());
        int fontWeight = fontWeightOf(node);
        String align = textAlignOf(node);
        boolean single = isSingleLine(node, fontSize);
        StringBuilder sb = new StringBuilder();
        sb.append("display:block;overflow:hidden;padding:").append(fmt(insetTop)).append("px 0 0 ")
                .append(fmt(insetLeft)).append("px;");
        sb.append("color:").append(colorOf(node, "#1f2937")).append(';');
        sb.append("font-size:").append(fontSize).append("px;font-weight:").append(fontWeight).append(';');
        String lh = lineHeightCss(node);
        sb.append(lh.isBlank() ? "line-height:" + Math.round(fontSize * 1.35d) + "px;" : lh);
        if (!"left".equals(align) && !"justify".equals(align)) {
            sb.append("text-align:").append(align).append(';');
        }
        if (single) {
            // 20261227-chenweihua STOP-STUDIO-AI-22 R2：单行文本不折行、不截断（字体回退宽度略宽于原页时避免省略号吞字）
            sb.append("white-space:nowrap;overflow:visible;");
        } else {
            sb.append("white-space:pre-wrap;word-break:break-word;");
        }
        return sb.toString();
    }

    /** 20261227-chenweihua STOP-STUDIO-AI-22 R2：抓取 DOM 序号（dom-N 的 N），用于浮层按真实 DOM 顺序绘制。 */
    private static int idOrder(AiGeneratedNode node) {
        String id = node.id() == null ? "" : node.id();
        int dash = id.lastIndexOf('-');
        if (dash >= 0 && dash + 1 < id.length()) {
            try {
                return Integer.parseInt(id.substring(dash + 1));
            } catch (NumberFormatException ignored) {
                // 非 dom-N 节点按原序排在后面
            }
        }
        return Integer.MAX_VALUE;
    }

    /** 20261227-chenweihua STOP-STUDIO-AI-22 R2：节点高度不超过约 1.6 倍行高时按单行文本渲染。 */
    private static boolean isSingleLine(AiGeneratedNode node, int fontSize) {
        Map<String, Object> style = node.style();
        double lineHeight = 0d;
        if (style != null && style.get("lineHeight") instanceof Number n && Double.isFinite(n.doubleValue())) {
            lineHeight = n.doubleValue();
        }
        if (lineHeight <= 0d) {
            lineHeight = Math.max(1, fontSize) * 1.35d;
        }
        return node.height() <= lineHeight * 1.6d + 2d;
    }

    private static double numOf(Map<String, Object> style, String key, double fallback, double min, double max) {
        if (style != null && style.get(key) instanceof Number n && Double.isFinite(n.doubleValue())) {
            double v = n.doubleValue();
            if (v >= min && v <= max) {
                return v;
            }
        }
        return fallback;
    }

    private static String lineHeightCss(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        if (style != null && style.get("lineHeight") instanceof Number n && Double.isFinite(n.doubleValue())) {
            double lh = n.doubleValue();
            if (lh >= 8d && lh <= 120d) {
                return "line-height:" + fmt(lh) + "px;";
            }
        }
        return "";
    }

    /** 20261227-chenweihua STOP-STUDIO-AI-22 R2：从 chart props.series 中取首个真实数值数组。 */
    private static double[] chartValues(AiGeneratedNode node) {
        Map<String, Object> props = node.props();
        if (props == null) {
            return null;
        }
        Object series = props.get("series");
        if (!(series instanceof List<?> list) || list.isEmpty()) {
            return null;
        }
        for (Object item : list) {
            Object data = null;
            if (item instanceof Map<?, ?> map) {
                data = map.get("data");
            }
            if (!(data instanceof List<?> dataList) || dataList.size() < 2) {
                continue;
            }
            List<Double> numbers = new ArrayList<>();
            for (Object value : dataList) {
                if (value instanceof Number num && Double.isFinite(num.doubleValue())) {
                    numbers.add(num.doubleValue());
                }
                if (numbers.size() >= 60) {
                    break;
                }
            }
            if (numbers.size() >= 2) {
                double[] out = new double[numbers.size()];
                for (int i = 0; i < numbers.size(); i++) {
                    out[i] = numbers.get(i);
                }
                return out;
            }
        }
        return null;
    }

    private static List<String> stringListProp(AiGeneratedNode node, String key) {
        Map<String, Object> props = node.props();
        if (props == null) {
            return List.of();
        }
        Object value = props.get(key);
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof String s && !s.isBlank()) {
                out.add(s.trim());
            } else if (item instanceof Map<?, ?> map && map.get("text") instanceof String s && !s.isBlank()) {
                out.add(s.trim());
            }
            if (out.size() >= 20) {
                break;
            }
        }
        return out;
    }

    private static String joinStrings(AiGeneratedNode node, String key, String separator) {
        List<String> list = stringListProp(node, key);
        if (list.isEmpty()) {
            return "";
        }
        return String.join(separator == null ? " " : separator, list);
    }

    private static String tickLabel(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.05d) {
            long rounded = Math.round(v);
            if (Math.abs(rounded) >= 1000L) {
                return String.format(Locale.ROOT, "%,d", rounded);
            }
            return String.valueOf(rounded);
        }
        if (Math.abs(v) >= 1000d) {
            return String.format(Locale.ROOT, "%.1fk", v / 1000d);
        }
        return String.format(Locale.ROOT, "%.1f", v);
    }

    /** 20261227-chenweihua STOP-STUDIO-AI-22 R2：真实数值轴的"整齐"刻度范围 [下界, 上界, 步长]。 */
    private static double[] niceBounds(double min, double max) {
        double span = max - min;
        if (!(span > 0d) || !Double.isFinite(span)) {
            return new double[]{min, max, 0d};
        }
        double rough = span / 7d;
        double mag = Math.pow(10d, Math.floor(Math.log10(rough)));
        double norm = rough / mag;
        double step;
        if (norm <= 1d) {
            step = 1d;
        } else if (norm <= 2d) {
            step = 2d;
        } else if (norm <= 2.5d) {
            step = 2.5d;
        } else if (norm <= 5d) {
            step = 5d;
        } else {
            step = 10d;
        }
        step *= mag;
        double lo = Math.floor(min / step) * step;
        double hi = Math.ceil(max / step) * step;
        if (hi <= lo) {
            hi = lo + step;
        }
        return new double[]{lo, hi, step};
    }

    private static String polygon(int cx, int cy, int r, String fill, String stroke, int strokeWidth) {
        StringBuilder points = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            double angle = -Math.PI / 2 + i * 2 * Math.PI / 5;
            double x = cx + r * Math.cos(angle);
            double y = cy + r * Math.sin(angle);
            points.append(fmt(x)).append(",").append(fmt(y));
            if (i < 4) {
                points.append(" ");
            }
        }
        return "<polygon points=\"" + points + "\" fill=\"" + ("none".equals(fill) ? "none" : fill)
                + "\" fill-opacity=\"" + ("none".equals(fill) ? "0" : "0.25")
                + "\" stroke=\"" + stroke + "\" stroke-width=\"" + strokeWidth + "\"/>";
    }

    private static String baseStyle(AiGeneratedNode node) {
        StringBuilder sb = new StringBuilder();
        Map<String, Object> style = node.style();
        String fill = fillColor(node);
        if (fill != null) {
            sb.append("background:").append(fill).append(';');
        }
        if (style != null && style.get("color") instanceof String c && isSafeColor(c)) {
            sb.append("color:").append(c.trim()).append(';');
        }
        return sb.toString();
    }

    private static void fillCss(AiGeneratedNode node, String fallback, boolean ignoreFill) {
        // 按钮固定品牌色，不依赖节点 fill，保证截图确定性
    }

    private static String fillColor(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        if (style == null) {
            return null;
        }
        Object fill = style.get("fill");
        if (fill instanceof Map<?, ?> map) {
            Object color = map.get("color");
            if (color instanceof String c && isSafeColor(c)) {
                return c.trim();
            }
        } else if (fill instanceof String c && isSafeColor(c)) {
            return c.trim();
        }
        return null;
    }

    private static String colorOf(AiGeneratedNode node, String fallback) {
        Map<String, Object> style = node.style();
        if (style != null && style.get("color") instanceof String c && isSafeColor(c)) {
            return c.trim();
        }
        return fallback;
    }

    private static int fontSizeOf(AiGeneratedNode node, double height) {
        Map<String, Object> style = node.style();
        if (style != null && style.get("fontSize") instanceof Number n && Double.isFinite(n.doubleValue())) {
            double v = n.doubleValue();
            if (v >= 6 && v <= 96) {
                return (int) Math.round(v);
            }
        }
        double guess = height * 0.5;
        return (int) Math.round(Math.max(12, Math.min(28, guess)));
    }

    private static int fontWeightOf(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        if (style != null && style.get("fontWeight") instanceof Number n && Double.isFinite(n.doubleValue())) {
            return (int) Math.round(n.doubleValue());
        }
        return 400;
    }

    private static String textAlignOf(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        if (style != null && style.get("textAlign") instanceof String s
                && List.of("left", "center", "right", "justify").contains(s.trim())) {
            return s.trim();
        }
        return "left";
    }

    private static String justifyForAlign(AiGeneratedNode node) {
        return switch (textAlignOf(node)) {
            case "center" -> "center";
            case "right" -> "flex-end";
            default -> "flex-start";
        };
    }

    private static String textOf(AiGeneratedNode node) {
        Map<String, Object> props = node.props();
        if (props != null) {
            for (String key : List.of("text", "title", "label", "value", "placeholder")) {
                Object value = props.get(key);
                if (value instanceof String s && !s.isBlank()) {
                    return s.trim();
                }
            }
        }
        return "";
    }

    private static String placeholderOf(AiGeneratedNode node) {
        Map<String, Object> props = node.props();
        if (props != null) {
            for (String key : List.of("placeholder", "value", "label", "text")) {
                Object value = props.get(key);
                if (value instanceof String s && !s.isBlank()) {
                    return s.trim();
                }
            }
        }
        return "";
    }

    private static String stringProp(AiGeneratedNode node, String key) {
        Map<String, Object> props = node.props();
        if (props == null) {
            return "";
        }
        Object value = props.get(key);
        return value instanceof String s ? s.trim() : "";
    }

    private static boolean isSafeColor(String raw) {
        String v = raw == null ? "" : raw.trim();
        if (v.isEmpty() || v.length() > 64) {
            return false;
        }
        String lower = v.toLowerCase(Locale.ROOT);
        if (lower.contains("url(") || lower.contains("expression(") || lower.contains("javascript:")
                || lower.contains("<") || lower.contains(">") || lower.contains(";") || lower.contains("{")) {
            return false;
        }
        return lower.startsWith("#") || lower.startsWith("rgb") || lower.startsWith("hsl")
                || lower.matches("[a-z]+");
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() > max ? value.substring(0, max) : value;
    }

    private static String escapeHtml(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(raw.length() + 16);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    private static String escapeXml(String raw) {
        return escapeHtml(raw);
    }

    private static String fmt(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.001) {
            return String.valueOf((long) Math.rint(v));
        }
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
