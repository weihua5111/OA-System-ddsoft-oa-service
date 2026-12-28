package org.flowengine.studio.application.ai.vision;

import org.flowengine.studio.application.ai.vision.sir.VisionOcrPort;
import org.flowengine.studio.application.ai.vision.sir.VisionVlmPort;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.flowengine.studio.domain.ai.vision.StudioVisionAsset;
import org.flowengine.studio.domain.ai.vision.StudioVisionAssetRepository;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.CRC32;

/**
 * STUDIO-AI-21 测试支撑：确定性 PNG 构造、内存仓储、Fake VLM/OCR 端口与默认配置。
 */
public final class VisionTestSupport {

    private VisionTestSupport() {
    }

    public static byte[] png(int width, int height) {
        return png(width, height, new Color(0xF5, 0xF7, 0xFA), null);
    }

    public static byte[] png(int width, int height, Color background, Color accent) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(background);
            g.fillRect(0, 0, width, height);
            if (accent != null) {
                g.setColor(accent);
                g.fillRect(width / 8, height / 8, width / 4, height / 4);
            }
        } finally {
            g.dispose();
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** 在 PNG 的 IEND 之前插入一个任意类型 chunk（用于验证元数据剥离）。 */
    public static byte[] insertPngChunk(byte[] png, String chunkType, byte[] data) {
        byte[] type = chunkType.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(type);
        if (data != null) {
            crc.update(data);
        }
        int iendStart = png.length - 12;
        ByteBuffer buffer = ByteBuffer.allocate(png.length + 12 + (data == null ? 0 : data.length));
        buffer.put(png, 0, iendStart);
        buffer.putInt(data == null ? 0 : data.length);
        buffer.put(type);
        if (data != null) {
            buffer.put(data);
        }
        buffer.putInt((int) crc.getValue());
        buffer.put(png, iendStart, 12);
        return buffer.array();
    }

    public static String sirJsonTextOnly(String text, String chartType, String chartTitle) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"page\":{\"title\":\"").append(escape(text)).append("\",\"archetype\":\"dashboard\"},");
        sb.append("\"tokens\":{\"colors\":[\"#1677ff\"],\"fontSizes\":[14,20]},");
        sb.append("\"sections\":[{\"id\":\"s1\",\"role\":\"content\",\"layout\":{\"type\":\"grid\",\"columns\":2},");
        sb.append("\"bbox\":[0,0,1440,900],\"children\":[");
        sb.append("{\"id\":\"el1\",\"catalogType\":\"page-shell\",\"bbox\":[0,0,1440,900]},");
        sb.append("{\"id\":\"el2\",\"catalogType\":\"heading\",\"text\":\"").append(escape(text))
                .append("\",\"bbox\":[40,24,320,32],\"style\":{\"color\":\"#1f2937\",\"fontSize\":20}},");
        sb.append("{\"id\":\"el3\",\"catalogType\":\"btn\",\"text\":\"查询\",\"bbox\":[1280,24,120,36]},");
        sb.append("{\"id\":\"el4\",\"catalogType\":\"data-table\",\"text\":\"订单列表\",\"bbox\":[40,360,1360,420]}");
        if (chartType != null) {
            sb.append(",{\"id\":\"el5\",\"catalogType\":\"chart-").append(escape(chartType))
                    .append("\",\"text\":\"").append(escape(chartTitle == null ? "趋势" : chartTitle))
                    .append("\",\"bbox\":[40,96,640,240],\"chart\":{\"type\":\"").append(escape(chartType))
                    .append("\",\"title\":\"").append(escape(chartTitle == null ? "趋势" : chartTitle))
                    .append("\",\"series\":[\"销售额\"],\"categories\":[\"1月\",\"2月\",\"3月\"]}}");
        }
        sb.append("]}]}");
        return sb.toString();
    }

    public static String escape(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static VisionSettings defaultSettings(Path tempDir) {
        VisionSettings settings = new VisionSettings();
        settings.setStorageDir(tempDir.resolve("vision-assets").toString());
        settings.setPlaywrightScript(tempDir.resolve("no-such-render-script.mjs").toString());
        settings.setRenderJavaFallback(true);
        settings.setPreviewBaseUrl("http://127.0.0.1:1");
        settings.setPreviewTokenTtlMs(60_000L);
        settings.setDiffMaxRounds(3);
        settings.setDiffSsimThreshold(0.80d);
        settings.setDiffMinDelta(0.002d);
        settings.setChunkHeight(900);
        settings.setChunkMinHeight(260);
        // 20261227-chenweihua R1：既有用例按单遍 VLM 调用断言；文本补漏由专项用例显式开启
        settings.setTextAuditEnabled(false);
        return settings;
    }

    /** 内存版受管资产仓储（行为与 MyBatis 实现一致：租户隔离 + sha 去重 + 自增 id）。 */
    public static class InMemoryVisionAssetRepository implements StudioVisionAssetRepository {
        private final AtomicLong ids = new AtomicLong(1000);
        private final Map<Long, StudioVisionAsset> byId = new LinkedHashMap<>();

        @Override
        public int insert(StudioVisionAsset asset) {
            if (asset.getId() == null) {
                asset.setId(ids.incrementAndGet());
            }
            byId.put(asset.getId(), asset);
            return 1;
        }

        @Override
        public StudioVisionAsset selectByIdAndTenant(Long id, String tenantId) {
            StudioVisionAsset asset = id == null ? null : byId.get(id);
            if (asset == null || !String.valueOf(asset.getTenantId()).equals(tenantId)) {
                return null;
            }
            return asset;
        }

        @Override
        public StudioVisionAsset selectBySha256(String tenantId, String sha256) {
            for (StudioVisionAsset asset : byId.values()) {
                if (String.valueOf(asset.getTenantId()).equals(tenantId)
                        && String.valueOf(asset.getSha256()).equals(sha256)) {
                    return asset;
                }
            }
            return null;
        }
    }

    /** 内存版生成 run 仓储（记录 insert/updateRun 调用，便于断言 run 摘要与 fidelityJson）。 */
    public static class InMemoryGenerationRepository implements StudioAiGenerationRepository {
        private final AtomicLong ids = new AtomicLong(500);
        private final Map<String, StudioAiGeneration> byRunId = new LinkedHashMap<>();
        public final List<String> operations = new ArrayList<>();

        @Override
        public int insert(StudioAiGeneration generation) {
            if (generation.getId() == null) {
                generation.setId(ids.incrementAndGet());
            }
            byRunId.put(generation.getRunId(), generation);
            operations.add("insert:" + generation.getRunId());
            return 1;
        }

        @Override
        public int updateRun(StudioAiGeneration generation) {
            String runId = generation.getRunId();
            if (runId != null) {
                byRunId.put(runId, generation);
            }
            operations.add("update:" + generation.getStatus());
            return 1;
        }

        @Override
        public StudioAiGeneration selectById(Long id) {
            return byRunId.values().stream().filter(r -> id != null && id.equals(r.getId())).findFirst().orElse(null);
        }

        @Override
        public StudioAiGeneration selectByRunId(String runId) {
            return byRunId.get(runId);
        }

        @Override
        public List<StudioAiGeneration> selectListByCondition(Long projectId, Long pageId, String status, int limit) {
            List<StudioAiGeneration> out = new ArrayList<>();
            for (StudioAiGeneration run : byRunId.values()) {
                if (status != null && !status.equals(run.getStatus())) {
                    continue;
                }
                out.add(run);
            }
            out.sort(Comparator.comparing(StudioAiGeneration::getCreateTime,
                    Comparator.nullsLast(Comparator.reverseOrder())));
            return out.subList(0, Math.min(limit, out.size()));
        }
    }

    /** Fake VLM：按调用顺序返回预设结果并记录请求（用于断言 capability/图片 data URL/提示词）。 */
    public static class FakeVlmPort implements VisionVlmPort {
        private final Deque<VlmResult> queue = new ArrayDeque<>();
        public final List<VlmRequest> requests = new ArrayList<>();

        public FakeVlmPort enqueue(String content, String finishReason) {
            queue.add(new VlmResult(content, finishReason, "vision-primary-deepseek-v4.1-flash-1214",
                    "deepseek-v4.1-flash-1214", 120, 80, 1));
            return this;
        }

        public FakeVlmPort enqueueText(String content) {
            return enqueue(content, "stop");
        }

        @Override
        public VlmResult complete(VlmRequest request) {
            requests.add(request);
            VlmResult next = queue.pollFirst();
            if (next == null) {
                return new VlmResult("{}", "stop", "vision-default", "fake-vision", 10, 5, 1);
            }
            return next;
        }
    }

    public static class FakeOcrPort implements VisionOcrPort {
        private final OcrResult result;

        public FakeOcrPort(OcrResult result) {
            this.result = result;
        }

        public static FakeOcrPort degraded() {
            return new FakeOcrPort(OcrResult.degraded("测试环境无 PaddleOCR/EasyOCR，已降级为 VLM 文本抽取（测试）"));
        }

        @Override
        public OcrResult recognize(byte[] imageBytes, int width, int height) {
            return result;
        }
    }
}
