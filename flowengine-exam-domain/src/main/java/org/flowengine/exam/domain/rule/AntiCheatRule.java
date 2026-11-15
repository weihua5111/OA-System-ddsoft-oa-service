package org.flowengine.exam.domain.rule;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * 防作弊规则（复刻前端 demo/logic/anti-cheat.ts）。
 * <p>
 * 切屏计数：上限 0 不限（仅记录）；达上限按 forceSubmit 决定强制交卷或仅记录；未达上限警告。
 * 复制/粘贴：disableCopy 时拦截并记录；退全屏：monitorFullscreen 时记录。纯函数不改输入。
 */
public final class AntiCheatRule {

    private AntiCheatRule() {
    }

    /** 处置结果：action=none/record/warn/force_submit */
    public record CheatResult(String action, boolean blocked, int switchCount, ObjectNode violation) {
    }

    private static String label(String type) {
        return switch (type) {
            case "switch_screen" -> "切屏";
            case "copy" -> "复制";
            case "paste" -> "粘贴";
            case "fullscreen_exit" -> "退出全屏";
            default -> type;
        };
    }

    /**
     * 登记一次违规。
     *
     * @param switchCount 当前切屏计数
     * @param type        违规类型
     * @param policy      防作弊策略节点（switchLimit/forceSubmit/disableCopy/monitorFullscreen）
     * @param now         时间戳
     * @param seq         违规序号（用于生成 id）
     * @param factory     构造 ObjectNode
     */
    public static CheatResult register(int switchCount, String type, JsonNode policy, long now, long seq,
                                       java.util.function.Supplier<ObjectNode> factory) {
        boolean disableCopy = policy.path("disableCopy").asBoolean(false);
        boolean monitorFullscreen = policy.path("monitorFullscreen").asBoolean(false);
        if ((type.equals("copy") || type.equals("paste")) && !disableCopy) {
            return new CheatResult("none", false, switchCount, null);
        }
        if (type.equals("fullscreen_exit") && !monitorFullscreen) {
            return new CheatResult("none", false, switchCount, null);
        }
        int limit = policy.path("switchLimit").asInt(0);
        String detail = type.equals("switch_screen")
                ? "切屏（第 " + (switchCount + 1) + " 次" + (limit > 0 ? "，上限 " + limit + " 次" : "") + "）"
                : label(type) + "行为被拦截并记录";
        ObjectNode v = factory.get();
        v.put("id", "v" + now + "_" + seq);
        v.put("type", type);
        v.put("time", now);
        v.put("detail", detail);

        if (type.equals("copy") || type.equals("paste")) {
            return new CheatResult("record", true, switchCount, v);
        }
        if (type.equals("fullscreen_exit")) {
            return new CheatResult("record", false, switchCount, v);
        }
        int newCount = switchCount + 1;
        if (limit <= 0) {
            return new CheatResult("record", false, newCount, v);
        }
        if (newCount >= limit) {
            boolean force = policy.path("forceSubmit").asBoolean(false);
            return new CheatResult(force ? "force_submit" : "record", false, newCount, v);
        }
        return new CheatResult("warn", false, newCount, v);
    }
}