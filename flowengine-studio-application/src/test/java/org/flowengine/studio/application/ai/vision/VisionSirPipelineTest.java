package org.flowengine.studio.application.ai.vision;

import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.flowengine.studio.application.ai.vision.sir.VisionOcrPort;
import org.flowengine.studio.application.ai.vision.sir.VisionSirPipeline;
import org.flowengine.studio.application.ai.vision.upload.VisionImageType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-21 WP2 感知管线验收：SIR 解析、OCR 降级/补漏、长图分块合并偏移、
 * 截断二分块重试、不可修复截断/非法 JSON 报错、请求不含日志级 base64 存留。
 */
@Tag("local")
class VisionSirPipelineTest {

    private final VisionSettings settings = new VisionSettings();
    private final VisionTestSupport.FakeVlmPort vlm = new VisionTestSupport.FakeVlmPort();

    {
        // 既有用例按单遍主感知 VLM 调用计数断言；文本补漏有专项用例
        settings.setTextAuditEnabled(false);
    }

    private VisionSirPipeline pipeline(VisionOcrPort ocr) {
        return new VisionSirPipeline(vlm, ocr, settings);
    }

    @Test
    void singleChunkProducesSirWithDegradedOcrRecorded() {
        byte[] image = VisionTestSupport.png(1440, 900);
        vlm.enqueueText(VisionTestSupport.sirJsonTextOnly("销售数据仪表盘", "line", "月度销售趋势"));

        VisionSirPipeline.PerceptionOutcome outcome = pipeline(VisionTestSupport.FakeOcrPort.degraded())
                .perceive(image, VisionImageType.PNG, 1440, 900, "asset-1", "sha-1", "生成仪表盘");

        SirDocument sir = outcome.sir();
        assertFalse(sir.getSections().isEmpty());
        assertTrue(sir.childCount() >= 5);
        assertEquals("销售数据仪表盘", sir.getPage().getTitle());
        assertTrue(outcome.ocrDegraded(), "无 PaddleOCR/EasyOCR 时必须如实降级");
        assertTrue(String.valueOf(outcome.ocrNote()).contains("降级"));
        assertTrue(outcome.ocrNote().contains("VLM"));
        assertEquals("vision-primary-deepseek-v4.1-flash-1214", outcome.endpoint());
        assertEquals("deepseek-v4.1-flash-1214", outcome.model());
        assertTrue(outcome.modelKey().contains("deepseek-v4.1-flash-1214"));
        assertEquals(1, outcome.vlmCalls());
        assertEquals(1, vlm.requests.size());
        assertEquals("vision", vlm.requests.get(0).capability());
        assertEquals(1, vlm.requests.get(0).imageDataUrls().size());
        assertTrue(vlm.requests.get(0).imageDataUrls().get(0).startsWith("data:image/png;base64,"));
        assertTrue(vlm.requests.get(0).prompt().contains("1440"));
        // SIR JSON/感知元信息不得保存原图 base64
        String sirJson = sir.toJson();
        assertFalse(sirJson.contains("data:image"));
        assertFalse(sirJson.contains("base64"));
        assertNotNull(sir.getPerception().get("ocr"));
        assertNotNull(sir.getPerception().get("vlm"));
    }

    @Test
    void nestedChildrenFromVlmArePreservedAsTree() {
        byte[] image = VisionTestSupport.png(1440, 900);
        String json = "{\"page\":{\"title\":\"嵌套表单\",\"archetype\":\"form\"},\"sections\":[{\"id\":\"s1\","
                + "\"role\":\"content\",\"layout\":{\"type\":\"row\"},\"bbox\":[0,0,1440,900],\"children\":["
                + "{\"id\":\"g1\",\"catalogType\":\"flex\",\"bbox\":[0,0,700,900],\"children\":["
                + "{\"id\":\"t1\",\"catalogType\":\"text\",\"text\":\"欢迎登录\",\"bbox\":[20,20,200,32]},"
                + "{\"id\":\"g2\",\"catalogType\":\"flex\",\"bbox\":[0,100,700,200],\"children\":["
                + "{\"id\":\"b1\",\"catalogType\":\"button\",\"text\":\"登录\",\"bbox\":[20,120,120,36]}]}]},"
                + "{\"id\":\"c1\",\"catalogType\":\"card\",\"bbox\":[700,0,700,900]}]}]}";
        vlm.enqueueText(json);

        VisionSirPipeline.PerceptionOutcome outcome = pipeline(VisionTestSupport.FakeOcrPort.degraded())
                .perceive(image, VisionImageType.PNG, 1440, 900, "asset-nested", "sha-nested", null);

        List<String> texts = outcome.sir().allChildren().stream()
                .map(SirDocument.Child::getText).filter(t -> t != null).toList();
        assertTrue(texts.contains("欢迎登录"), "嵌套层级的文本子项必须保留");
        assertTrue(texts.contains("登录"), "多层嵌套的可交互子项必须保留");
        assertTrue(outcome.sir().childCount() >= 4, "容器节点本身与嵌套后代都应保留，实际 " + outcome.sir().childCount());
        assertTrue(outcome.sir().allChildren().stream().anyMatch(c -> "card".equals(c.getCatalogType())),
                "顶层容器节点不得丢失");
        // R1：嵌套 children 以树保留（不再摊平），供映射阶段重建 parentId 层级
        SirDocument.Child g1 = outcome.sir().getSections().get(0).getChildren().stream()
                .filter(c -> "g1".equals(c.getId())).findFirst().orElseThrow();
        assertNotNull(g1.getChildren(), "g1 的嵌套 children 必须保留");
        assertEquals(2, g1.getChildren().size(), "g1 下应有 text 与嵌套 flex 两个子项");
        SirDocument.Child g2 = g1.getChildren().stream()
                .filter(c -> "g2".equals(c.getId())).findFirst().orElseThrow();
        assertNotNull(g2.getChildren());
        assertEquals("b1", g2.getChildren().get(0).getId(), "多层嵌套结构必须逐层保留");
    }

    @Test
    void ocrBlocksMissingFromVlmAreMergedAsTextChildren() {
        byte[] image = VisionTestSupport.png(1440, 900);
        vlm.enqueueText(VisionTestSupport.sirJsonTextOnly("销售数据仪表盘", null, null));
        VisionOcrPort ocrPort = new VisionTestSupport.FakeOcrPort(new VisionOcrPort.OcrResult(
                List.of(new VisionOcrPort.OcrBlock("OCR遗漏文本", new double[]{10, 10, 120, 24}, 0.92)),
                "paddleocr-cli", false, null));

        VisionSirPipeline.PerceptionOutcome outcome = pipeline(ocrPort)
                .perceive(image, VisionImageType.PNG, 1440, 900, "asset-2", "sha-2", null);

        assertFalse(outcome.ocrDegraded());
        assertEquals("paddleocr-cli", outcome.ocrEngine());
        boolean found = outcome.sir().allChildren().stream()
                .anyMatch(c -> "OCR遗漏文本".equals(c.getText()) && "ocr".equals(c.getTextSource()));
        assertTrue(found, "OCR 识别到但 VLM 遗漏的文本必须以 text 子项补齐并标记 textSource=ocr");
    }

    @Test
    void longImageChunksAreMergedWithBboxOffset() {
        settings.setChunkHeight(900);
        byte[] image = VisionTestSupport.png(1440, 1800);
        vlm.enqueueText(VisionTestSupport.sirJsonTextOnly("长页面", null, null));
        vlm.enqueueText(VisionTestSupport.sirJsonTextOnly("长页面", null, null));

        VisionSirPipeline.PerceptionOutcome outcome = pipeline(VisionTestSupport.FakeOcrPort.degraded())
                .perceive(image, VisionImageType.PNG, 1440, 1800, "asset-3", "sha-3", null);

        assertEquals(2, vlm.requests.size());
        assertFalse(outcome.chunkingDegraded());
        assertEquals(2, outcome.chunkInfos().size(), "1800/900 应分为 2 块");
        assertEquals(0, outcome.splitCount(), "正常分块不算截断重试分片");
        int childrenPerChunk = 4;
        assertEquals(childrenPerChunk * 2, outcome.sir().childCount());
        double minTop = outcome.sir().allChildren().stream()
                .filter(c -> "el2".equals(c.getId()) || (c.getId() != null && c.getId().contains("el2")))
                .mapToDouble(c -> c.getBbox() == null ? -1 : c.getBbox()[1])
                .min().orElse(-1);
        double maxTop = outcome.sir().allChildren().stream()
                .filter(c -> c.getId() != null && c.getId().contains("el2"))
                .mapToDouble(c -> c.getBbox() == null ? -1 : c.getBbox()[1])
                .max().orElse(-1);
        assertEquals(24d, minTop, 0.001, "第一块 bbox 保持原 y");
        assertEquals(924d, maxTop, 0.001, "第二块 bbox 应偏移 +900");
    }

    @Test
    void truncatedOutputSplitsIntoSubChunksAndRecovers() {
        settings.setChunkHeight(1800);
        settings.setChunkMinHeight(260);
        byte[] image = VisionTestSupport.png(1440, 900);
        vlm.enqueue("{\"page\":{\"title\":\"截断\",\"archetype\":\"dashboard\"},\"sections\":[{\"id\":\"s1\",\"children\":[",
                "length");
        vlm.enqueueText(VisionTestSupport.sirJsonTextOnly("销售数据仪表盘", null, null));
        vlm.enqueueText(VisionTestSupport.sirJsonTextOnly("销售数据仪表盘", null, null));

        VisionSirPipeline.PerceptionOutcome outcome = pipeline(VisionTestSupport.FakeOcrPort.degraded())
                .perceive(image, VisionImageType.PNG, 1440, 900, "asset-4", "sha-4", null);

        assertEquals(3, outcome.vlmCalls(), "1 次截断 + 2 次二分块调用");
        assertEquals(1, outcome.truncationRetries());
        assertEquals(1, outcome.splitCount());
        assertEquals(4 * 2, outcome.sir().childCount());
        double maxTop = outcome.sir().allChildren().stream()
                .filter(c -> c.getId() != null && c.getId().contains("el2"))
                .mapToDouble(c -> c.getBbox() == null ? -1 : c.getBbox()[1])
                .max().orElse(-1);
        assertEquals(24d + 450d, maxTop, 0.001, "二分块下半部分 bbox 偏移 +450");
    }

    @Test
    void textAuditAddsMissingTextsAndEnrichesPlaceholdersWithCallAndTokenAccounting() {
        settings.setTextAuditEnabled(true);
        byte[] image = VisionTestSupport.png(1440, 900);
        vlm.enqueueText("{\"page\":{\"title\":\"查询页\",\"archetype\":\"list\"},\"sections\":[{\"id\":\"s1\","
                + "\"role\":\"content\",\"bbox\":[0,0,1440,900],\"children\":["
                + "{\"id\":\"el1\",\"catalogType\":\"input\",\"bbox\":[40,40,240,36]}]}]}");
        // 第二遍文本补漏：新增标题文本 + 命中 input 控件补 placeholder
        vlm.enqueueText("{\"texts\":[{\"text\":\"基本资料\",\"bbox\":[40,16,120,20]},"
                + "{\"text\":\"请输入客户名称\",\"bbox\":[48,48,180,24]}]}");

        VisionSirPipeline.PerceptionOutcome outcome = pipeline(VisionTestSupport.FakeOcrPort.degraded())
                .perceive(image, VisionImageType.PNG, 1440, 900, "asset-ta", "sha-ta", null);

        assertEquals(2, outcome.vlmCalls(), "主感知 1 次 + 文本补漏 1 次");
        assertEquals(2, vlm.requests.size());
        assertEquals(240, outcome.promptTokens(), "两次调用 promptTokens 均须计入");
        assertEquals(160, outcome.completionTokens(), "两次调用 completionTokens 均须计入");
        assertTrue(vlm.requests.get(1).prompt().contains("文本补漏专用请求"), "第二次请求应为文本补漏提示词");
        List<SirDocument.Child> all = outcome.sir().allChildren();
        assertTrue(all.stream().anyMatch(c -> "基本资料".equals(c.getText())
                && "vlm-text-audit".equals(c.getTextSource())), "缺失文本必须以 text 子项追加");
        SirDocument.Child input = all.stream().filter(c -> "input".equals(c.getCatalogType())).findFirst().orElseThrow();
        assertEquals("请输入客户名称", input.getProps().get("placeholder"), "命中表单控件的文本写入 placeholder，不重复建节点");

        Object perception = outcome.sir().getPerception();
        assertNotNull(perception);
        @SuppressWarnings("unchecked")
        Map<String, Object> vlmInfo = (Map<String, Object>) ((Map<String, Object>) perception).get("vlm");
        assertEquals(1, vlmInfo.get("textAuditCalls"));
        assertEquals(2, vlmInfo.get("textAuditTextsAdded"));
        assertEquals(1, vlmInfo.get("textAuditTextsEnriched"));
        @SuppressWarnings("unchecked")
        Map<String, Object> textAudit = (Map<String, Object>) ((Map<String, Object>) perception).get("textAudit");
        assertEquals(Boolean.TRUE, textAudit.get("enabled"));
        assertEquals(1, textAudit.get("calls"));
    }

    @Test
    void unrecoverableTruncationThrowsSirTruncated() {
        settings.setChunkHeight(1800);
        settings.setChunkMinHeight(1000); // 900 不高出最小可切分高度 → 不允许再分块
        byte[] image = VisionTestSupport.png(1440, 900);
        vlm.enqueue("{\"sections\":[", "length");
        vlm.enqueue("{\"sections\":[", "length");

        VisionException error = assertThrows(VisionException.class,
                () -> pipeline(VisionTestSupport.FakeOcrPort.degraded())
                        .perceive(image, VisionImageType.PNG, 1440, 900, "asset-5", "sha-5", null));
        assertEquals(VisionConstants.ERR_SIR_TRUNCATED, error.code());
        assertEquals(2, vlm.requests.size(), "截断后应进行 1 次修复重试");
    }

    @Test
    void unrecoverableInvalidJsonThrowsSirInvalidJson() {
        settings.setChunkHeight(1800);
        settings.setChunkMinHeight(1000);
        byte[] image = VisionTestSupport.png(1440, 900);
        vlm.enqueueText("这不是一个 JSON 对象");
        vlm.enqueueText("仍然不是 JSON 对象");

        VisionException error = assertThrows(VisionException.class,
                () -> pipeline(VisionTestSupport.FakeOcrPort.degraded())
                        .perceive(image, VisionImageType.PNG, 1440, 900, "asset-6", "sha-6", null));
        assertEquals(VisionConstants.ERR_SIR_INVALID, error.code());
    }
}
