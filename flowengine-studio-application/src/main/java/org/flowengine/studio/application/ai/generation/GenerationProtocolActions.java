package org.flowengine.studio.application.ai.generation;

import java.util.List;

/**
 * 20261227-chenweihua STUDIO-AI-12：数据/事件生成协议白名单与枚举。
 * <p>
 * 唯一真源为 {@code spec/studio/generation-protocol/data-events-v1.json}（以及只读的
 * {@code spec/studio/ui-document-v2.schema.json} 触发器枚举）；本类与其逐序一致，由
 * {@code GenerationDataEventsContractTest} 强校验。
 * <ul>
 *   <li>{@link #READ_ONLY_ACTIONS}：生成 dataSources[].type=action 仅允许绑定的只读受管 Action；</li>
 *   <li>{@link #CONTROLLED_WRITE_ACTIONS}：生成事件 submitForm 仅允许绑定的受治理写 Action（HITL 默认开启）；</li>
 *   <li>{@link #EVENT_ACTION_TYPES}：生成事件动作类型白名单（不含 openUrl/raiseEvent 等外链或任意事件）；</li>
 *   <li>{@link #FULL_TRIGGERS}/{@link #PAGE_TRIGGERS}：触发器等 UI Document v2 Schema。</li>
 * </ul>
 */
public final class GenerationProtocolActions {

    public static final String CONTRACT_PATH = "spec/studio/generation-protocol/data-events-v1.json";

    /** 只读受管 Action 白名单（与 spec/actions 中 QUERY 动作对齐）。 */
    public static final List<String> READ_ONLY_ACTIONS = List.of(
            "studio.page.list",
            "studio.page.detail",
            "studio.project.list",
            "studio.project.detail",
            "studio.component.list",
            "studio.component.detail",
            "studio.template.list",
            "studio.asset.list",
            "studio.variable.list",
            "studio.event.list",
            "studio.version.list",
            "studio.release.list",
            "studio.release.detail",
            "studio.canvas.list",
            "studio.comment.list",
            "studio.view.get"
    );

    /** 受治理写 Action 白名单（仅事件 submitForm 可绑定；HITL 默认 requiresConfirmation=true）。 */
    public static final List<String> CONTROLLED_WRITE_ACTIONS = List.of(
            "studio.page.patch",
            "studio.page.update",
            "studio.page.create",
            "studio.event.save",
            "studio.variable.save",
            "studio.project.update",
            "studio.release.create"
    );

    /** 生成事件允许的动作类型（与 data-events-v1.json / data-events.schema.json 逐序一致）。 */
    public static final List<String> EVENT_ACTION_TYPES = List.of(
            "navigate", "back", "openDrawer", "openOverlay", "closeOverlay",
            "toast", "validateForm", "submitForm", "fetchData", "setVariable",
            "conditional", "wait", "showHide", "focus", "refreshComponent", "scrollTo", "setText"
    );

    /** 与 ui-document-v2.schema.json $defs.trigger.enum 逐序一致。 */
    public static final List<String> FULL_TRIGGERS = List.of(
            "pageLoad", "pageShow", "pageReady", "pageHide", "pageUnload",
            "click", "doubleClick", "contextMenu", "press", "release", "longPress",
            "hoverEnter", "hoverLeave", "hover", "mouseMove",
            "swipeLeft", "swipeRight", "swipeUp", "swipeDown",
            "keyDown", "keyUp", "focus", "blur", "change", "input", "submit",
            "shake", "load", "delay", "scroll", "move", "rotate", "resize",
            "scrollIntoView", "visibilityChange", "custom"
    );

    /** 页面级事件允许的触发器（节点级事件禁止这些 trigger）。 */
    public static final List<String> PAGE_TRIGGERS = List.of(
            "pageLoad", "pageShow", "pageReady", "pageHide", "pageUnload"
    );

    private GenerationProtocolActions() {
    }

    public static boolean isReadOnlyAction(String actionCode) {
        return actionCode != null && READ_ONLY_ACTIONS.contains(actionCode.trim());
    }

    public static boolean isControlledWriteAction(String actionCode) {
        return actionCode != null && CONTROLLED_WRITE_ACTIONS.contains(actionCode.trim());
    }

    public static boolean isAllowedEventActionType(String type) {
        return type != null && EVENT_ACTION_TYPES.contains(type.trim());
    }

    public static boolean isPageTrigger(String trigger) {
        return trigger != null && PAGE_TRIGGERS.contains(trigger.trim());
    }

    public static boolean isNodeTrigger(String trigger) {
        return trigger != null && FULL_TRIGGERS.contains(trigger.trim()) && !PAGE_TRIGGERS.contains(trigger.trim());
    }

    /** dataProxy 允许执行的生成 Action：只读 ∪ 受治理写（写操作的 HITL 由内层网关强制）。 */
    public static boolean isProxyAllowedAction(String actionCode) {
        return actionCode != null
                && (isReadOnlyAction(actionCode) || isControlledWriteAction(actionCode));
    }
}
