package org.flowengine.studio.application.ai.vision.diff;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.flowengine.studio.application.ai.vision.metrics.VisionImageMetrics;
import org.flowengine.studio.application.ai.vision.render.DraftRenderResult;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.springframework.stereotype.Service;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP3：视觉 diff 迭代（SSIM 驱动，定点 patch，≤3 轮）。
 * <p>
 * 每轮以参考图与当前渲染图的亮度分块差异定位差异最大的瓦片，只对落在这些瓦片内的节点做定点样式修正：
 * <ul>
 *   <li>文本类节点：取参考图 bbox 内最深像素色（文本色近似）修正 style.color；</li>
 *   <li>容器类节点（card/frame/statistic）：取参考图 bbox 内主色修正 style.fill；</li>
 *   <li>其余类型不猜测、不修改；补丁前后 SSIM 提升不足 minDelta 立即回滚并停止。</li>
 * </ul>
 * 轮次上限硬限制 ≤3（配置更大也截断），每轮记录 SSIM/增量/命中节点，便于审计。
 */
@Slf4j
@Service
public class VisionDiffLoop {

    private static final int MAX_ALLOWED_ROUNDS = 3;
    private static final int TILE_COLS = 8;
    private static final int TILE_ROWS = 5;
    private static final int TOP_TILES = 6;
    private static final double TILE_MIN_DIFF = 4.0d;
    private static final int MAX_PATCH_NODES = 40;
    private static final Set<String> TEXT_COLOR_TYPES = Set.of("text", "tag", "badge");
    // 20261227-chenweihua STOP-STUDIO-AI-22 R2：可修正底色的容器/控件类型扩充（仍只取参考图主色、受
    // 提升幅度校验与回滚保护，阈值/轮次上限不变；chart 不在此列，其 SVG 自绘白底补丁无效果）
    private static final Set<String> FILL_TYPES = Set.of("card", "frame", "statistic", "pageHeader", "menu",
            "button", "tabs", "table", "codeBlock", "input", "textarea", "select", "grid", "flex", "split",
            "biz-calendar", "alert", "tag", "badge", "pagination", "breadcrumb", "checkbox", "radio", "switch");

    @FunctionalInterface
    public interface Renderer {
        DraftRenderResult render(int round, List<AiGeneratedNode> nodes);
    }

    public record RoundRecord(
            int round,
            double ssim,
            double delta,
            double pixelDiffRatio,
            List<String> patchedNodeIds,
            boolean accepted,
            String renderMethod,
            List<String> worstTiles
    ) {
    }

    public record DiffOutcome(
            List<AiGeneratedNode> nodes,
            byte[] finalPng,
            double initialSsim,
            double finalSsim,
            int rounds,
            boolean converged,
            boolean stabilized,
            String stopReason,
            List<RoundRecord> roundRecords,
            DraftRenderResult lastRender
    ) {
    }

    public DiffOutcome iterate(String sampleId, byte[] referencePng, List<AiGeneratedNode> initialNodes,
                               Renderer renderer, VisionSettings settings) {
        List<AiGeneratedNode> current = new ArrayList<>(initialNodes == null ? List.of() : initialNodes);
        List<RoundRecord> records = new ArrayList<>();
        VisionSettings cfg = settings == null ? new VisionSettings() : settings;
        int maxRounds = Math.max(0, Math.min(MAX_ALLOWED_ROUNDS, cfg.getDiffMaxRounds()));
        double threshold = cfg.getDiffSsimThreshold() > 0 ? cfg.getDiffSsimThreshold() : 0.80d;
        double minDelta = cfg.getDiffMinDelta() > 0 ? cfg.getDiffMinDelta() : 0.002d;
        if (referencePng == null || referencePng.length == 0) {
            DraftRenderResult fail = renderer.render(0, current);
            return new DiffOutcome(current, fail == null ? null : fail.png(), 0d, 0d, 0, false, false,
                    "reference-missing", records, fail);
        }
        DraftRenderResult render0 = renderer.render(0, current);
        if (render0 == null || !render0.ok() || render0.png() == null || render0.png().length == 0) {
            return new DiffOutcome(current, null, 0d, 0d, 0, false, false, "render-failed", records, render0);
        }
        VisionImageMetrics.SsimResult base;
        try {
            base = VisionImageMetrics.ssim(referencePng, render0.png());
        } catch (RuntimeException e) {
            log.warn("[StudioAiVision][diff] 初始渲染图对比失败 sample={}: {}", sampleId, safe(e.getMessage()));
            return new DiffOutcome(current, render0.png(), 0d, 0d, 0, false, false, "render-undecodable",
                    records, render0);
        }
        double initialSsim = base.ssim();
        double currentSsim = initialSsim;
        byte[] currentPng = render0.png();
        DraftRenderResult lastRender = render0;
        if (currentSsim >= threshold) {
            return new DiffOutcome(current, currentPng, round4(initialSsim), round4(currentSsim), 0,
                    true, true, "threshold-reached", records, lastRender);
        }
        if (maxRounds == 0) {
            return new DiffOutcome(current, currentPng, round4(initialSsim), round4(currentSsim), 0,
                    false, true, "max-rounds-disabled", records, lastRender);
        }
        BufferedImage refImg = VisionImageMetrics.decode(referencePng);
        String stopReason = "max-rounds";
        for (int round = 1; round <= maxRounds; round++) {
            if (refImg == null) {
                stopReason = "reference-undecodable";
                break;
            }
            BufferedImage renderImg = VisionImageMetrics.decode(currentPng);
            if (renderImg == null) {
                stopReason = "render-undecodable";
                break;
            }
            BufferedImage aligned = (renderImg.getWidth() == refImg.getWidth()
                    && renderImg.getHeight() == refImg.getHeight())
                    ? renderImg : VisionImageMetrics.resize(renderImg, refImg.getWidth(), refImg.getHeight());
            PatchPlan plan = planPatch(refImg, aligned, current);
            DraftRenderResult nextRender;
            if (plan.changedIds.isEmpty()) {
                records.add(new RoundRecord(round, round4(currentSsim), 0d, round4(base.pixelDiffRatio()),
                        List.of(), false, "no-patch", plan.worstTiles));
                stopReason = "no-patch-candidates";
                break;
            }
            nextRender = renderer.render(round, plan.nodes);
            if (nextRender == null || !nextRender.ok() || nextRender.png() == null) {
                records.add(new RoundRecord(round, round4(currentSsim), 0d, 0d, plan.changedIds, false,
                        nextRender == null ? "render-failed" : nextRender.method(), plan.worstTiles));
                stopReason = "render-failed";
                break;
            }
            VisionImageMetrics.SsimResult next;
            try {
                next = VisionImageMetrics.ssim(referencePng, nextRender.png());
            } catch (RuntimeException e) {
                records.add(new RoundRecord(round, round4(currentSsim), 0d, 0d, plan.changedIds, false,
                        nextRender.method(), plan.worstTiles));
                stopReason = "render-undecodable";
                break;
            }
            double delta = next.ssim() - currentSsim;
            boolean accepted = delta >= minDelta;
            records.add(new RoundRecord(round, round4(next.ssim()), round4(delta),
                    round4(next.pixelDiffRatio()), plan.changedIds, accepted, nextRender.method(),
                    plan.worstTiles));
            if (!accepted) {
                stopReason = "no-improvement";
                break;
            }
            current = plan.nodes;
            currentPng = nextRender.png();
            currentSsim = next.ssim();
            lastRender = nextRender;
            if (currentSsim >= threshold) {
                stopReason = "threshold-reached";
                break;
            }
        }
        boolean converged = currentSsim >= threshold;
        boolean stabilized = !"max-rounds".equals(stopReason);
        return new DiffOutcome(List.copyOf(current), currentPng, round4(initialSsim), round4(currentSsim),
                records.size(), converged, stabilized, stopReason, List.copyOf(records), lastRender);
    }

    private record PatchPlan(List<AiGeneratedNode> nodes, List<String> changedIds, List<String> worstTiles) {
    }

    private PatchPlan planPatch(BufferedImage ref, BufferedImage render, List<AiGeneratedNode> nodes) {
        int width = ref.getWidth();
        int height = ref.getHeight();
        double[] refLuma = VisionImageMetrics.luma(ref);
        double[] renderLuma = VisionImageMetrics.luma(render);
        int tileW = Math.max(1, width / TILE_COLS);
        int tileH = Math.max(1, height / TILE_ROWS);
        List<TileScore> scores = new ArrayList<>();
        for (int row = 0; row < TILE_ROWS; row++) {
            for (int col = 0; col < TILE_COLS; col++) {
                int x0 = col * tileW;
                int y0 = row * tileH;
                int x1 = col == TILE_COLS - 1 ? width : Math.min(width, x0 + tileW);
                int y1 = row == TILE_ROWS - 1 ? height : Math.min(height, y0 + tileH);
                double sum = 0;
                long count = 0;
                for (int y = y0; y < y1; y++) {
                    int base = y * width;
                    for (int x = x0; x < x1; x++) {
                        sum += Math.abs(refLuma[base + x] - renderLuma[base + x]);
                        count++;
                    }
                }
                double mean = count == 0 ? 0d : sum / count;
                if (mean >= TILE_MIN_DIFF) {
                    scores.add(new TileScore("tile-" + row + "-" + col, x0, y0, x1, y1, mean));
                }
            }
        }
        scores.sort(Comparator.comparingDouble(TileScore::meanDiff).reversed());
        List<TileScore> worst = scores.subList(0, Math.min(TOP_TILES, scores.size()));
        List<String> worstNames = worst.stream().map(TileScore::id).toList();
        if (worst.isEmpty()) {
            return new PatchPlan(List.copyOf(nodes), List.of(), worstNames);
        }
        List<AiGeneratedNode> out = new ArrayList<>(nodes.size());
        List<String> changed = new ArrayList<>();
        int patchedCount = 0;
        for (AiGeneratedNode node : nodes) {
            AiGeneratedNode updated = null;
            if (patchedCount < MAX_PATCH_NODES && isTouchingWorst(node, worst, width, height)) {
                String type = node.type() == null ? "" : node.type();
                int x0 = (int) Math.round(node.left());
                int y0 = (int) Math.round(node.top());
                int x1 = (int) Math.round(node.left() + node.width());
                int y1 = (int) Math.round(node.top() + node.height());
                if (TEXT_COLOR_TYPES.contains(type)) {
                    String sampled = VisionImageMetrics.darkestColorHex(ref, x0, y0, x1, y1);
                    String existing = node.style() == null ? null
                            : (node.style().get("color") instanceof String s ? s : null);
                    if (sampled != null && VisionImageMetrics.colorDistance(existing, sampled) > 24d) {
                        Map<String, Object> style = new LinkedHashMap<>(node.style() == null ? Map.of() : node.style());
                        style.put("color", sampled);
                        updated = withStyle(node, style);
                    }
                } else if (FILL_TYPES.contains(type)) {
                    String sampled = VisionImageMetrics.dominantColorHex(ref, x0, y0, x1, y1);
                    String existing = existingFill(node);
                    if (sampled != null && VisionImageMetrics.colorDistance(existing, sampled) > 24d) {
                        Map<String, Object> style = new LinkedHashMap<>(node.style() == null ? Map.of() : node.style());
                        Map<String, Object> paint = new LinkedHashMap<>();
                        paint.put("type", "solid");
                        paint.put("color", sampled);
                        paint.put("opacity", 1d);
                        style.put("fill", paint);
                        updated = withStyle(node, style);
                    }
                }
            }
            if (updated != null) {
                out.add(updated);
                changed.add(node.id());
                patchedCount++;
            } else {
                out.add(node);
            }
        }
        return new PatchPlan(List.copyOf(out), List.copyOf(changed), worstNames);
    }

    private static boolean isTouchingWorst(AiGeneratedNode node, List<TileScore> worst, int imgW, int imgH) {
        double nx0 = clamp(node.left(), 0, imgW);
        double ny0 = clamp(node.top(), 0, imgH);
        double nx1 = clamp(node.left() + node.width(), 0, imgW);
        double ny1 = clamp(node.top() + node.height(), 0, imgH);
        double nodeArea = Math.max(1d, (nx1 - nx0) * (ny1 - ny0));
        double cx = (nx0 + nx1) / 2d;
        double cy = (ny0 + ny1) / 2d;
        for (TileScore tile : worst) {
            if (cx >= tile.x0 && cx <= tile.x1 && cy >= tile.y0 && cy <= tile.y1) {
                return true;
            }
            double ix0 = Math.max(nx0, tile.x0);
            double iy0 = Math.max(ny0, tile.y0);
            double ix1 = Math.min(nx1, tile.x1);
            double iy1 = Math.min(ny1, tile.y1);
            if (ix1 > ix0 && iy1 > iy0) {
                double overlap = (ix1 - ix0) * (iy1 - iy0);
                if (overlap / nodeArea >= 0.2d) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String existingFill(AiGeneratedNode node) {
        Map<String, Object> style = node.style();
        if (style == null) {
            return null;
        }
        Object fill = style.get("fill");
        if (fill instanceof Map<?, ?> map && map.get("color") instanceof String c) {
            return c;
        }
        return fill instanceof String s ? s : null;
    }

    private static AiGeneratedNode withStyle(AiGeneratedNode node, Map<String, Object> style) {
        return new AiGeneratedNode(node.id(), node.type(), node.parentId(), node.name(),
                node.left(), node.top(), node.width(), node.height(), node.rotate(), style, node.props());
    }

    private record TileScore(String id, int x0, int y0, int x1, int y1, double meanDiff) {
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double round4(double v) {
        return Math.round(v * 10000d) / 10000d;
    }

    private static String safe(String message) {
        if (message == null) {
            return "unknown";
        }
        return message.length() > 160 ? message.substring(0, 160) : message;
    }
}
