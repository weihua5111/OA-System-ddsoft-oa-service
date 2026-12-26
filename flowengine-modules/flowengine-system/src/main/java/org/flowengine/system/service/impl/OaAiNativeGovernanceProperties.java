package org.flowengine.system.service.impl;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * OA 六模块 AI 原生写入分级与一键关闭配置（20261227-chenweihua，v5 9.5 G0～G2）。
 *
 * <p>作用范围：日历/帮文库/文件管理/信息门户/数据查询/OKR 看板六个 feature 已登记的 27 个 Action。
 * 依赖：Spring Boot ConfigurationProperties；被依赖：OaAiNativeGovernanceService。
 * 约束：
 * <ul>
 *   <li>G0 仅只读；G1 增加写动作 dryRun 预演（草稿）；G2 增加确认型写入（L2/L3 仍走网关 HITL，L4 永久禁止 Agent 自动执行）。</li>
 *   <li>默认 disabled-actions 收纳尚未有「真实写执行 + 影子对比」证据的写动作，未过门能力仅以关闭态存在。</li>
 *   <li>enabled=false 一键关闭后六模块 Action 全部拒绝，经典 REST 完全不受影响。</li>
 * </ul>
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "oa.ai-native")
public class OaAiNativeGovernanceProperties {

    /** 六模块只读动作（与 spec/features/registry.json 六个 feature 的 actions 一致）。 */
    public static final List<String> QUERY_ACTIONS = List.of(
            "calendar.event.list",
            "helpdocs.config.get",
            "helpdocs.doc.list",
            "file.list",
            "file.detail",
            "infoportal.article.list",
            "infoportal.article.detail",
            "dataquery.config.list",
            "dataquery.config.detail",
            "dataquery.query.run",
            "okr.cycle.list",
            "okr.objective.list",
            "d50301.okr.query",
            "d50302.okr.review.query"
    );

    /** 六模块写动作（与 spec/features/registry.json 六个 feature 的 actions 一致）。 */
    public static final List<String> WRITE_ACTIONS = List.of(
            "calendar.event.create",
            "calendar.event.update",
            "calendar.event.delete",
            "helpdocs.config.save",
            "file.folder.create",
            "file.rename",
            "file.move",
            "file.delete",
            "infoportal.article.publish",
            "infoportal.article.update",
            "dataquery.config.status",
            "d50301.okr.align",
            "d50302.okr.score.finalize"
    );

    /** 20261227-chenweihua：已有真实写执行/影子对比证据的写动作，G2 才允许真正落库；其余默认关闭。 */
    public static final List<String> DEFAULT_DISABLED_ACTIONS = List.of(
            "calendar.event.update",
            "calendar.event.delete",
            "file.rename",
            "file.move",
            "file.delete",
            "infoportal.article.update",
            "d50302.okr.score.finalize"
    );

    /** 租户/全局一键关闭 AI 原生写入口；关闭后传统 REST 保持 100% 可用。 */
    private boolean enabled = true;

    /** 开放门：G0 只读 / G1 只读+草稿（写动作仅 dryRun） / G2 确认型写入。 */
    private String stage = "G2";

    /** 降级回滚窗口（秒），默认 5 分钟。 */
    private int rollbackSeconds = 300;

    /** 明确禁止 AI 通道执行的写动作（未过门能力仅以关闭态存在）。 */
    private List<String> disabledActions = new ArrayList<>(DEFAULT_DISABLED_ACTIONS);

    /** 灰度租户（为空且其余灰度维度也为空表示不限制灰度）。 */
    private List<String> grayTenants = new ArrayList<>();

    /** 灰度部门 ID（字符串形式，与 LoginUser.deptId 对应）。 */
    private List<String> grayDeptIds = new ArrayList<>();

    /** 灰度角色 key（与 LoginUser.roles[].roleKey 对应）。 */
    private List<String> grayRoleKeys = new ArrayList<>();

    public String normalizedStage() {
        String value = stage == null ? "" : stage.trim().toUpperCase();
        return switch (value) {
            case "G0", "G1", "G2" -> value;
            default -> "G0";
        };
    }

    public static boolean isOaAction(String actionCode) {
        return actionCode != null
                && (QUERY_ACTIONS.contains(actionCode) || WRITE_ACTIONS.contains(actionCode));
    }

    public static List<String> allActions() {
        List<String> all = new ArrayList<>(QUERY_ACTIONS.size() + WRITE_ACTIONS.size());
        all.addAll(QUERY_ACTIONS);
        all.addAll(WRITE_ACTIONS);
        return all;
    }
}
