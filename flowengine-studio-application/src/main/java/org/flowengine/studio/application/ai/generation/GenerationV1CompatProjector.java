package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.StudioAiStreamEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * SSE v2 → v1 兼容投影：把 v2 事件流投影为既有 v1 事件词汇
 * （stage / delta / result / draft / error），保持旧前端的流式消费语义：
 * <ul>
 *   <li>run_started → stage preparing；plan / sir / visual_diff / validation → 不额外发事件；</li>
 *   <li>delta → delta（原样透传文本）；section → stage validating；</li>
 *   <li>repair → stage repairing；diff → stage previewing；</li>
 *   <li>draft 事件先缓存 draftId/preview，run 成功后按 v1 顺序（先 result 后 draft）在
 *       {@link #complete(GenerationRunResult)} 补发；</li>
 *   <li>error 事件立即投影为 v1 error；</li>
 *   <li>done 在 {@link #complete(GenerationRunResult)} 汇总。</li>
 * </ul>
 * 既有 {@code POST /studio/ai/generate} v1 端点保持原样不修改；本投影用于新端点
 * {@code protocol=v1} 兼容开关与旧客户端迁移。
 * 20261227-chenweihua STUDIO-AI-08 WP2
 */
public final class GenerationV1CompatProjector {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private boolean errorEmitted;
    private boolean draftSeen;
    private String draftId;
    private String previewJson;

    /** 处理一个 v2 事件，返回应立即发出的 v1 事件列表（可能为空）。 */
    public List<StudioAiStreamEvent> onEvent(GenerationEvent event) {
        if (event == null) {
            return List.of();
        }
        Map<String, Object> data = event.data();
        switch (event.type()) {
            case RUN_STARTED:
                return List.of(StudioAiStreamEvent.stage("preparing", "正在准备提示词"));
            case PLAN:
                return List.of(StudioAiStreamEvent.stage("planning", "正在规划页面结构"));
            case DELTA: {
                String text = data.get("text") == null ? null : String.valueOf(data.get("text"));
                if (text == null || text.isEmpty()) {
                    return List.of();
                }
                return List.of(StudioAiStreamEvent.delta(text));
            }
            case SECTION:
                return List.of(StudioAiStreamEvent.stage("validating", "正在校验结构化结果"));
            case REPAIR: {
                Object round = data.get("round");
                return List.of(StudioAiStreamEvent.stage("repairing",
                        "正在修正生成结果（第 " + (round == null ? "1" : round) + " 轮）"));
            }
            case DIFF:
                return List.of(StudioAiStreamEvent.stage("previewing", "正在生成差异预览并保存草稿"));
            case DRAFT: {
                draftSeen = true;
                Object id = data.get("draftId");
                draftId = id == null ? null : String.valueOf(id);
                Object preview = data.get("preview");
                previewJson = preview == null ? null : writeJson(preview);
                return List.of();
            }
            case ERROR: {
                errorEmitted = true;
                String message = data.get("message") == null
                        ? "AI 生成失败" : String.valueOf(data.get("message"));
                return List.of(StudioAiStreamEvent.error(message));
            }
            case SIR:
            case VISUAL_DIFF:
            case VALIDATION:
            case DONE:
            default:
                return List.of();
        }
    }

    /** run 结束后补发 v1 收尾事件：成功 → result（+ 已缓存的 draft）；失败且未发过 error → error。 */
    public List<StudioAiStreamEvent> complete(GenerationRunResult result) {
        List<StudioAiStreamEvent> out = new ArrayList<>();
        if (result == null) {
            return out;
        }
        if (result.succeeded()) {
            if (result.result() != null) {
                out.add(StudioAiStreamEvent.result(result.result()));
            }
            if (draftSeen && draftId != null) {
                out.add(StudioAiStreamEvent.draft(draftId, previewJson != null ? previewJson : result.previewJson()));
            }
            return out;
        }
        if (!errorEmitted) {
            String code = result.errorCode() == null ? "GENERATION_FAILED" : result.errorCode();
            out.add(StudioAiStreamEvent.error("AI 生成失败: " + code));
        }
        return out;
    }

    private static String writeJson(Object value) {
        if (value instanceof String text) {
            return text;
        }
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }
}
