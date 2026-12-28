package org.flowengine.studio.application.ai.vision.render;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP3：确定性 Java2D 降级渲染器（Playwright 不可用时的兜底）。
 * <p>
 * 直接从已校验的 UI Document 节点绘制到指定视口 PNG，不依赖浏览器/网络/字体下载；
 * 输出确定性（同输入同输出），仅用于保留视觉 diff 链路与可观测性，方法标记为 {@code java2d-fallback}。
 */
@Slf4j
@Component
public class Java2DPreviewRenderer {

    private static final Color BG = new Color(0xF0F2F5);
    private static final Color[] PALETTE = {
            new Color(0x1677FF), new Color(0x52C41A), new Color(0xFAAD14),
            new Color(0xEB2F96), new Color(0x722ED1), new Color(0x13C2C2)
    };
    private static final double[] PATTERN = {0.42, 0.68, 0.55, 0.82, 0.61, 0.74, 0.35};

    public String name() {
        return "java2d-fallback";
    }

    public DraftRenderResult render(List<AiGeneratedNode> nodes, VisionViewport viewport) {
        long started = System.currentTimeMillis();
        VisionViewport vp = viewport == null ? VisionViewport.desktop() : viewport;
        try {
            BufferedImage image = new BufferedImage(vp.width(), vp.height(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.setColor(BG);
                g.fillRect(0, 0, vp.width(), vp.height());
                if (nodes != null) {
                    for (AiGeneratedNode node : nodes) {
                        if (node != null) {
                            drawNode(g, node, vp);
                        }
                    }
                }
            } finally {
                g.dispose();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            long duration = System.currentTimeMillis() - started;
            DraftRenderResult result = DraftRenderResult.success(false, name(), out.toByteArray(),
                    vp.width(), vp.height(), vp.dpr(), duration);
            result = result.withMeta("engine", "java2d-deterministic-fallback");
            return result;
        } catch (Exception e) {
            log.warn("[StudioAiVision][render] Java2D 降级渲染失败: {}", safe(e.getMessage()));
            return DraftRenderResult.failure(name(), safe(e.getMessage()), System.currentTimeMillis() - started);
        }
    }

    private void drawNode(Graphics2D g, AiGeneratedNode node, VisionViewport vp) {
        int x = (int) Math.round(node.left());
        int y = (int) Math.round(node.top());
        int w = (int) Math.max(1, Math.round(node.width()));
        int h = (int) Math.max(1, Math.round(node.height()));
        if (x >= vp.width() || y >= vp.height() || x + w <= 0 || y + h <= 0) {
            return;
        }
        Shape oldClip = g.getClip();
        g.setClip(null);
        g.clipRect(Math.max(0, x), Math.max(0, y),
                Math.min(vp.width() - Math.max(0, x), x + w - Math.max(0, x)),
                Math.min(vp.height() - Math.max(0, y), y + h - Math.max(0, y)));
        String type = node.type() == null ? "" : node.type();
        String text = firstText(node);
        Color fill = fillColor(node);
        switch (type) {
            case "text" -> {
                if (fill != null) {
                    g.setColor(fill);
                    g.fillRect(x, y, w, h);
                }
                Color fg = textColor(node, new Color(0x1F2937));
                int size = fontSize(node, h);
                g.setFont(font(Font.PLAIN, size));
                g.setColor(fg);
                drawClippedText(g, text, x + 2, y, w - 4, h, alignOf(node));
            }
            case "button" -> {
                g.setColor(new Color(0x1677FF));
                g.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
                g.setColor(Color.WHITE);
                g.setFont(font(Font.BOLD, 14));
                drawCenteredText(g, text.isBlank() ? "按钮" : text, x, y, w, h);
            }
            case "input", "textarea", "date", "select" -> {
                g.setColor(Color.WHITE);
                g.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
                g.setColor(new Color(0xD9D9D9));
                g.setStroke(new BasicStroke(1f));
                g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 12, 12));
                g.setColor(new Color(0x8C8C8C));
                g.setFont(font(Font.PLAIN, 13));
                String ph = prop(node, "placeholder");
                if (ph.isBlank()) {
                    ph = prop(node, "label");
                }
                drawClippedText(g, ph, x + 12, y, w - 24, h, "left");
            }
            case "card", "frame", "surface" -> {
                g.setColor(fill != null ? fill : Color.WHITE);
                g.fill(new RoundRectangle2D.Double(x, y, w, h, 16, 16));
                g.setColor(new Color(0xE5E7EB));
                g.setStroke(new BasicStroke(1f));
                g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 16, 16));
                if ("card".equals(type)) {
                    String title = prop(node, "title");
                    if (!title.isBlank()) {
                        g.setColor(new Color(0x1F2937));
                        g.setFont(font(Font.BOLD, 15));
                        drawClippedText(g, title, x + 16, y + 10, w - 32, h - 20, "left");
                    }
                }
            }
            case "table" -> {
                g.setColor(Color.WHITE);
                g.fillRect(x, y, w, h);
                g.setColor(new Color(0xFAFAFA));
                g.fillRect(x, y, w, Math.min(36, h));
                g.setColor(new Color(0xE5E7EB));
                g.setStroke(new BasicStroke(1f));
                g.drawRect(x, y, w, h);
                g.setColor(new Color(0xE5E7EB));
                g.drawLine(x, y + Math.min(36, h), x + w, y + Math.min(36, h));
                for (int row = y + 36; row < y + h; row += 38) {
                    g.drawLine(x, row, x + w, row);
                }
                g.setColor(new Color(0x4B5563));
                g.setFont(font(Font.BOLD, 13));
                String header = prop(node, "title");
                drawClippedText(g, header.isBlank() ? (text.isBlank() ? "数据表格" : text) : header,
                        x + 12, y, w - 24, Math.min(36, h), "left");
            }
            case "chart" -> drawChart(g, node, x, y, w, h);
            case "image" -> {
                g.setColor(new Color(0xE5E7EB));
                g.fillRect(x, y, w, h);
                g.setColor(new Color(0xD1D5DB));
                g.drawRect(x, y, w, h);
                g.setColor(new Color(0x6B7280));
                g.setFont(font(Font.PLAIN, 12));
                drawCenteredText(g, "▣ 图片", x, y, w, h);
            }
            case "avatar" -> {
                g.setColor(new Color(0xDBEAFE));
                g.fill(new Ellipse2D.Double(x, y, Math.min(w, h), Math.min(w, h)));
                g.setColor(new Color(0x1D4ED8));
                g.setFont(font(Font.BOLD, Math.max(10, Math.min(w, h) / 2)));
                drawCenteredText(g, text.isEmpty() ? "用" : text.substring(0, 1), x, y, Math.min(w, h), Math.min(w, h));
            }
            case "tag", "badge" -> {
                g.setColor(new Color(0xE6F4FF));
                g.fill(new RoundRectangle2D.Double(x, y, w, h, 8, 8));
                g.setColor(new Color(0x1677FF));
                g.setFont(font(Font.PLAIN, 12));
                drawCenteredText(g, text, x, y, w, h);
            }
            case "statistic" -> {
                g.setColor(Color.WHITE);
                g.fill(new RoundRectangle2D.Double(x, y, w, h, 16, 16));
                g.setColor(new Color(0xE5E7EB));
                g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 16, 16));
                g.setColor(new Color(0x6B7280));
                g.setFont(font(Font.PLAIN, 12));
                drawClippedText(g, prop(node, "label"), x + 14, y + 6, w - 28, h / 2, "left");
                g.setColor(new Color(0x111827));
                g.setFont(font(Font.BOLD, 24));
                String value = prop(node, "value");
                drawClippedText(g, value.isBlank() ? text : value, x + 14, y + h / 2 - 4, w - 28, h / 2, "left");
            }
            case "pageHeader" -> {
                g.setColor(Color.WHITE);
                g.fillRect(x, y, w, h);
                g.setColor(new Color(0xE5E7EB));
                g.drawLine(x, y + h - 1, x + w, y + h - 1);
                g.setColor(new Color(0x111827));
                g.setFont(font(Font.BOLD, 18));
                String title = prop(node, "title");
                drawClippedText(g, title.isBlank() ? text : title, x + 24, y, w - 48, h, "left");
            }
            case "menu" -> {
                g.setColor(new Color(0x001529));
                g.fillRect(x, y, w, h);
                g.setColor(new Color(0x1677FF));
                g.fillRect(x, y, w, Math.min(36, h));
                g.setFont(font(Font.PLAIN, 13));
                String[] items = {"工作台", "业务管理", "数据报表", "系统设置"};
                int rowH = 36;
                for (int i = 0; i < items.length && y + i * rowH < y + h; i++) {
                    g.setColor(i == 0 ? Color.WHITE : new Color(0xE5E7EB));
                    drawClippedText(g, i == 0 ? items[i] : items[i], x + 20, y + i * rowH, w - 40, rowH, "left");
                }
            }
            case "tabs" -> {
                g.setColor(new Color(0xE5E7EB));
                g.drawLine(x, y + h - 1, x + w, y + h - 1);
                g.setColor(new Color(0x1677FF));
                g.setFont(font(Font.BOLD, 14));
                drawClippedText(g, text.isBlank() ? "选项卡" : text, x + 12, y, w - 24, h, "left");
            }
            case "divider" -> {
                g.setColor(new Color(0xE5E7EB));
                g.drawLine(x, y + h / 2, x + w, y + h / 2);
                if (!text.isBlank()) {
                    g.setColor(new Color(0x9CA3AF));
                    g.setFont(font(Font.PLAIN, 12));
                    drawCenteredText(g, text, x, y, w, h);
                }
            }
            case "progress" -> {
                g.setColor(new Color(0xF0F0F0));
                g.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
                g.setColor(new Color(0x1677FF));
                g.fill(new RoundRectangle2D.Double(x, y, Math.max(1, w * 0.6), h, 12, 12));
            }
            case "alert" -> {
                g.setColor(new Color(0xE6F4FF));
                g.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
                g.setColor(new Color(0x91CAFF));
                g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 12, 12));
                g.setColor(new Color(0x1E40AF));
                g.setFont(font(Font.PLAIN, 13));
                String content = text.isBlank() ? prop(node, "title") : text;
                drawClippedText(g, content, x + 12, y, w - 24, h, "left");
            }
            case "checkbox", "radio", "switch" -> {
                g.setColor(Color.WHITE);
                g.fillRect(x, y + h / 2 - 7, 14, 14);
                g.setColor(new Color(0x9CA3AF));
                g.drawRect(x, y + h / 2 - 7, 14, 14);
                g.setColor(new Color(0x374151));
                g.setFont(font(Font.PLAIN, 13));
                drawClippedText(g, text, x + 20, y, w - 20, h, "left");
            }
            case "flex", "grid", "split", "space" -> {
                if (fill != null) {
                    g.setColor(fill);
                    g.fillRect(x, y, w, h);
                }
            }
            default -> {
                g.setColor(new Color(255, 255, 255));
                g.fillRect(x, y, w, h);
                g.setColor(new Color(0xE5E7EB));
                g.drawRect(x, y, w, h);
                g.setColor(new Color(0x6B7280));
                g.setFont(font(Font.PLAIN, 12));
                drawCenteredText(g, text.isBlank() ? type : text, x, y, w, h);
            }
        }
        g.setClip(oldClip);
    }

    private void drawChart(Graphics2D g, AiGeneratedNode node, int x, int y, int w, int h) {
        g.setColor(Color.WHITE);
        g.fillRect(x, y, w, h);
        g.setColor(new Color(0xE5E7EB));
        g.drawRect(x, y, w, h);
        String chartType = prop(node, "chartType");
        if (chartType.isBlank()) {
            chartType = "line";
        }
        String title = prop(node, "title");
        int padTop = title.isBlank() ? 24 : 38;
        int padLeft = Math.min(40, Math.max(12, w / 8));
        int padRight = 16;
        int padBottom = 24;
        int plotW = Math.max(10, w - padLeft - padRight);
        int plotH = Math.max(10, h - padTop - padBottom);
        if (!title.isBlank()) {
            g.setColor(new Color(0x1F2937));
            g.setFont(font(Font.BOLD, 14));
            drawCenteredText(g, title, x, y + 4, w, 24);
        }
        g.setColor(new Color(0xEEF0F3));
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i <= 4; i++) {
            int gy = y + padTop + (int) Math.round(plotH * i / 4.0);
            g.drawLine(x + padLeft, gy, x + padLeft + plotW, gy);
        }
        g.setColor(new Color(0xD1D5DB));
        g.drawLine(x + padLeft, y + padTop + plotH, x + padLeft + plotW, y + padTop + plotH);
        switch (chartType) {
            case "pie" -> {
                int size = Math.min(plotW, plotH) - 8;
                int cx = x + padLeft + (plotW - size) / 2;
                int cy = y + padTop + (plotH - size) / 2;
                double[] spans = {0.38, 0.26, 0.2, 0.16};
                double start = 90;
                for (int i = 0; i < spans.length; i++) {
                    g.setColor(PALETTE[i % PALETTE.length]);
                    g.fill(new Arc2D.Double(cx, cy, size, size, start, -spans[i] * 360, Arc2D.PIE));
                    start -= spans[i] * 360;
                }
            }
            case "bar", "column" -> {
                int count = PATTERN.length;
                double slot = (double) plotW / count;
                int barW = (int) Math.max(3, slot * 0.5);
                for (int i = 0; i < count; i++) {
                    int bh = (int) Math.round(plotH * PATTERN[i]);
                    int bx = x + padLeft + (int) Math.round(slot * i + (slot - barW) / 2);
                    int by = y + padTop + plotH - bh;
                    g.setColor(PALETTE[0]);
                    g.fill(new RoundRectangle2D.Double(bx, by, barW, bh, 4, 4));
                }
            }
            case "area", "line", "scatter" -> {
                int count = PATTERN.length;
                int[] xs = new int[count];
                int[] ys = new int[count];
                for (int i = 0; i < count; i++) {
                    xs[i] = x + padLeft + (int) Math.round(plotW * i / (double) (count - 1));
                    ys[i] = y + padTop + plotH - (int) Math.round(plotH * PATTERN[i]);
                }
                if ("area".equals(chartType)) {
                    g.setColor(new Color(0x1677FF));
                    java.awt.Polygon poly = new java.awt.Polygon();
                    poly.addPoint(xs[0], y + padTop + plotH);
                    for (int i = 0; i < count; i++) {
                        poly.addPoint(xs[i], ys[i]);
                    }
                    poly.addPoint(xs[count - 1], y + padTop + plotH);
                    g.setColor(new Color(22, 119, 255, 46));
                    g.fillPolygon(poly);
                }
                g.setColor(PALETTE[0]);
                g.setStroke(new BasicStroke(2.5f));
                if (!"scatter".equals(chartType)) {
                    for (int i = 0; i < count - 1; i++) {
                        g.drawLine(xs[i], ys[i], xs[i + 1], ys[i + 1]);
                    }
                }
                for (int i = 0; i < count; i++) {
                    g.fillOval(xs[i] - 4, ys[i] - 4, 8, 8);
                }
            }
            case "radar" -> {
                int cx = x + padLeft + plotW / 2;
                int cy = y + padTop + plotH / 2;
                int r = Math.max(10, Math.min(plotW, plotH) / 2 - 6);
                for (int ring = 1; ring <= 3; ring++) {
                    int rr = (int) Math.round(r * ring / 3.0);
                    g.setColor(new Color(0xEEF0F3));
                    g.drawPolygon(pentagon(cx, cy, rr));
                }
                int rr = (int) Math.round(r * 0.72);
                g.setColor(new Color(22, 119, 255, 64));
                g.fillPolygon(pentagon(cx, cy, rr));
                g.setColor(PALETTE[0]);
                g.setStroke(new BasicStroke(2f));
                g.drawPolygon(pentagon(cx, cy, rr));
            }
            case "gauge" -> {
                int cx = x + padLeft + plotW / 2;
                int cy = y + padTop + plotH / 2 + 10;
                int r = Math.max(10, Math.min(plotW / 2, plotH) - 8);
                g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(0xE5E7EB));
                g.draw(new Arc2D.Double(cx - r, cy - r, 2 * r, 2 * r, 0, 180, Arc2D.OPEN));
                g.setColor(PALETTE[0]);
                g.draw(new Arc2D.Double(cx - r, cy - r, 2 * r, 2 * r, 180, -112, Arc2D.OPEN));
            }
            default -> {
                int count = PATTERN.length;
                int[] xs = new int[count];
                int[] ys = new int[count];
                for (int i = 0; i < count; i++) {
                    xs[i] = x + padLeft + (int) Math.round(plotW * i / (double) (count - 1));
                    ys[i] = y + padTop + plotH - (int) Math.round(plotH * PATTERN[i]);
                }
                g.setColor(PALETTE[0]);
                g.setStroke(new BasicStroke(2.5f));
                for (int i = 0; i < count - 1; i++) {
                    g.drawLine(xs[i], ys[i], xs[i + 1], ys[i + 1]);
                }
            }
        }
    }

    private static java.awt.Polygon pentagon(int cx, int cy, int r) {
        java.awt.Polygon p = new java.awt.Polygon();
        for (int i = 0; i < 5; i++) {
            double angle = -Math.PI / 2 + i * 2 * Math.PI / 5;
            p.addPoint((int) Math.round(cx + r * Math.cos(angle)), (int) Math.round(cy + r * Math.sin(angle)));
        }
        return p;
    }

    private static void drawClippedText(Graphics2D g, String text, int x, int y, int w, int h, String align) {
        if (text == null || text.isBlank() || w <= 0 || h <= 0) {
            return;
        }
        FontMetrics fm = g.getFontMetrics();
        int ascent = fm.getAscent();
        int descent = fm.getDescent();
        int baseline = y + (h + ascent - descent) / 2;
        if ("center".equals(align) || "right".equals(align)) {
            String fitted = fitText(fm, text, w);
            int tw = fm.stringWidth(fitted);
            int tx = "center".equals(align) ? x + (w - tw) / 2 : x + w - tw;
            g.drawString(fitted, tx, baseline);
        } else {
            g.drawString(fitText(fm, text, w), x, baseline);
        }
    }

    private static void drawCenteredText(Graphics2D g, String text, int x, int y, int w, int h) {
        drawClippedText(g, text, x, y, w, h, "center");
    }

    private static String fitText(FontMetrics fm, String text, int maxWidth) {
        if (text == null) {
            return "";
        }
        String single = text.replace('\n', ' ').replace('\r', ' ');
        if (fm.stringWidth(single) <= maxWidth) {
            return single;
        }
        String ellipsis = "…";
        int ellipsisWidth = fm.stringWidth(ellipsis);
        int end = single.length();
        while (end > 0 && fm.stringWidth(single.substring(0, end)) + ellipsisWidth > maxWidth) {
            end--;
        }
        return single.substring(0, Math.max(0, end)) + ellipsis;
    }

    private static Font font(int style, int size) {
        int s = Math.max(8, Math.min(96, size));
        Font preferred = new Font("Microsoft YaHei", style, s);
        if (preferred.canDisplay('中')) {
            return preferred;
        }
        return new Font(Font.SANS_SERIF, style, s);
    }

    private static int fontSize(AiGeneratedNode node, int height) {
        Map<String, Object> style = node.style();
        if (style != null && style.get("fontSize") instanceof Number n && Double.isFinite(n.doubleValue())) {
            double v = n.doubleValue();
            if (v >= 6 && v <= 96) {
                return (int) Math.round(v);
            }
        }
        return (int) Math.round(Math.max(12, Math.min(28, height * 0.5)));
    }

    private static String alignOf(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        if (style != null && style.get("textAlign") instanceof String s
                && List.of("left", "center", "right").contains(s.trim())) {
            return s.trim();
        }
        return "left";
    }

    private static Color textColor(AiGeneratedNode node, Color fallback) {
        String raw = rawColor(node);
        return raw == null ? fallback : parseColor(raw, fallback);
    }

    private static Color fillColor(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        if (style == null) {
            return null;
        }
        Object fill = style.get("fill");
        if (fill instanceof Map<?, ?> map && map.get("color") instanceof String c) {
            return parseColor(c, null);
        }
        if (fill instanceof String c) {
            return parseColor(c, null);
        }
        return null;
    }

    private static String rawColor(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        if (style != null && style.get("color") instanceof String c && !c.isBlank()) {
            return c.trim();
        }
        return null;
    }

    private static Color parseColor(String raw, Color fallback) {
        if (raw == null) {
            return fallback;
        }
        String v = raw.trim().toLowerCase(Locale.ROOT);
        try {
            if (v.startsWith("#")) {
                String hex = v.substring(1);
                if (hex.length() == 3) {
                    hex = "" + hex.charAt(0) + hex.charAt(0) + hex.charAt(1) + hex.charAt(1)
                            + hex.charAt(2) + hex.charAt(2);
                }
                if (hex.length() == 6) {
                    return new Color(Integer.parseInt(hex, 16));
                }
                if (hex.length() == 8) {
                    int rgba = (int) Long.parseLong(hex, 16);
                    return new Color((rgba >> 24) & 0xFF, (rgba >> 16) & 0xFF, (rgba >> 8) & 0xFF, rgba & 0xFF);
                }
                return fallback;
            }
            if (v.startsWith("rgb")) {
                int open = v.indexOf('(');
                int close = v.indexOf(')');
                if (open > 0 && close > open) {
                    String[] parts = v.substring(open + 1, close).split(",");
                    if (parts.length >= 3) {
                        int r = (int) Double.parseDouble(parts[0].trim());
                        int gr = (int) Double.parseDouble(parts[1].trim());
                        int b = (int) Double.parseDouble(parts[2].trim());
                        int a = parts.length >= 4 ? (int) Math.round(Double.parseDouble(parts[3].trim()) * 255) : 255;
                        return new Color(clamp255(r), clamp255(gr), clamp255(b), clamp255(a));
                    }
                }
                return fallback;
            }
            Map<String, Color> named = Map.of(
                    "white", Color.WHITE, "black", Color.BLACK, "red", Color.RED, "blue", Color.BLUE,
                    "green", new Color(0x52C41A), "gray", Color.GRAY, "grey", Color.GRAY,
                    "transparent", null);
            if ("transparent".equals(v)) {
                return fallback;
            }
            return named.getOrDefault(v, fallback);
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static int clamp255(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static String firstText(AiGeneratedNode node) {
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

    private static String prop(AiGeneratedNode node, String key) {
        Map<String, Object> props = node.props();
        if (props == null) {
            return "";
        }
        Object value = props.get(key);
        return value instanceof String s ? s.trim() : "";
    }

    private static String safe(String message) {
        if (message == null) {
            return "unknown";
        }
        return message.length() > 180 ? message.substring(0, 180) : message;
    }
}
