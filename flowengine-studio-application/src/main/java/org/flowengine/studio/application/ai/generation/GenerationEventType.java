package org.flowengine.studio.application.ai.generation;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * SSE v2 事件枚举（唯一真源：与 spec/studio/generation-protocol/v2.json 的 events 键逐字一致）。
 * <p>
 * 顺序即协议文档中的事件清单顺序：run_started / plan / delta / sir / section / visual_diff /
 * validation / repair / diff / draft / error / done。
 * 20261227-chenweihua STUDIO-AI-08 WP2
 */
public enum GenerationEventType {

    RUN_STARTED("run_started"),
    PLAN("plan"),
    DELTA("delta"),
    SIR("sir"),
    SECTION("section"),
    VISUAL_DIFF("visual_diff"),
    VALIDATION("validation"),
    REPAIR("repair"),
    DIFF("diff"),
    DRAFT("draft"),
    ERROR("error"),
    DONE("done");

    private final String wireName;

    GenerationEventType(String wireName) {
        this.wireName = wireName;
    }

    /** SSE 事件名（event: 行）。 */
    public String wireName() {
        return wireName;
    }

    public static Optional<GenerationEventType> fromWire(String wireName) {
        if (wireName == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(type -> type.wireName.equals(wireName))
                .findFirst();
    }

    public static List<String> wireNames() {
        return Arrays.stream(values()).map(GenerationEventType::wireName).toList();
    }
}
