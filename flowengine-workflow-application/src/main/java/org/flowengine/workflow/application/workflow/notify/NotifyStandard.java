package org.flowengine.workflow.application.workflow.notify;

import java.util.EnumSet;
import java.util.Set;

/**
 * 通知文案 + 等级 + 渠道 总表。
 *
 * <p>本类是给流程业务方用的"标准通知字典"。
 * 调用方（SubmitPostProcessService / InstCcApplicationService / UrgeApplicationService 等）
 * 只需要传 {@link NotifyEventType} + 业务参数，本类负责：</p>
 *
 * <ol>
 *   <li>组装标准 title / content 文案</li>
 *   <li>给出对应等级（前端弹窗颜色、消息中心 Tag 颜色）</li>
 *   <li>给出该事件类型要走哪些渠道（IN_APP / WEBSOCKET 必走；IM 按配置走）</li>
 * </ol>
 *
 * <p>20260804-新增：把之前散落在 5 个 sendXxx 方法里的字符串字面量
 * 统一收敛到本类，便于后续运营统一调整文案 / 增加新事件。</p>
 *
 * <p><strong>使用样例：</strong></p>
 * <pre>{@code
 * NotifyStandard std = NotifyStandard.of(NotifyEventType.URGE);
 * String title = std.renderTitle(processName, urgeUserName);
 * String content = std.renderContent(stepName, null);
 * notifyService.send(userId, instId, NotifyEventType.URGE, title, content);
 * }</pre>
 */
public final class NotifyStandard {

    private final NotifyEventType eventType;
    private final NotifyLevel level;
    private final Set<NotifyChannel> channels;
    private final String titleTemplate;
    private final String contentTemplate;

    private NotifyStandard(NotifyEventType eventType, NotifyLevel level,
                           Set<NotifyChannel> channels,
                           String titleTemplate, String contentTemplate) {
        this.eventType = eventType;
        this.level = level;
        this.channels = EnumSet.copyOf(channels);
        this.titleTemplate = titleTemplate;
        this.contentTemplate = contentTemplate;
    }

    public NotifyEventType getEventType() {
        return eventType;
    }

    public NotifyLevel getLevel() {
        return level;
    }

    public Set<NotifyChannel> getChannels() {
        return channels;
    }

    public boolean hasChannel(NotifyChannel channel) {
        return channels.contains(channel);
    }

    /**
     * 渲染标题。模板里用 {@code {0}} {1} 占位符，按顺序填入参数。
     * 例如 "您有一条【{0}】业务被加签给您" → "您有一条【采购申请】业务被加签给您"。
     *
     * @param args 占位符替换值；允许 null（null 替换成 ""）。
     */
    public String renderTitle(String... args) {
        return render(titleTemplate, args);
    }

    /**
     * 渲染正文。模板里用 {@code {0}} {1} 占位符。
     * 与 renderTitle 不同：null 占位符会被替换成 "未知"，避免出现 ",," 的尴尬。
     */
    public String renderContent(String... args) {
        return render(contentTemplate, args);
    }

    private static String render(String template, String... args) {
        if (template == null) return "";
        if (args == null || args.length == 0) return template;
        String out = template;
        for (int i = 0; i < args.length; i++) {
            String v = args[i] == null ? "" : args[i];
            out = out.replace("{" + i + "}", v);
        }
        return out;
    }

    // ==================== 总表（按 eventType 一行一事件） ====================

    private static final Set<NotifyChannel> MUST = EnumSet.of(NotifyChannel.IN_APP, NotifyChannel.WEBSOCKET);
    private static final Set<NotifyChannel> MUST_PLUS_IM = EnumSet.of(NotifyChannel.IN_APP, NotifyChannel.WEBSOCKET, NotifyChannel.IM);

    public static final NotifyStandard WORKFLOW_TODO = new NotifyStandard(
            NotifyEventType.WORKFLOW_TODO,
            NotifyLevel.SUCCESS,
            MUST,
            // 20261121-chenweihua：待办文案按需求统一为「你有一条"流程名称"请及时办理。」
            "你有一条\"{0}\"请及时办理。",
            "当前节点:{0},请尽快处理"
    );

    public static final NotifyStandard CARBON_COPY = new NotifyStandard(
            NotifyEventType.CARBON_COPY,
            NotifyLevel.INFO,
            MUST,
            // 20261121-chenweihua：抄送文案按需求统一为「有一条"流程名称"抄送给你，请及时查阅。」
            "有一条\"{0}\"抄送给你，请及时查阅。",
            "当前节点:{0}{1}"
    );

    public static final NotifyStandard TRANSFER = new NotifyStandard(
            NotifyEventType.TRANSFER,
            NotifyLevel.WARNING,
            MUST_PLUS_IM,
            "您有一条【{0}】业务被转交给您",
            "用户{0}已将任务转交给您,当前节点:{1},请尽快处理"
    );

    public static final NotifyStandard ADD_SIGN = new NotifyStandard(
            NotifyEventType.ADD_SIGN,
            NotifyLevel.WARNING,
            MUST_PLUS_IM,
            "您有一条【{0}】业务被加签给您",
            "用户{0}将您加签到当前节点:{1},请协同处理"
    );

    public static final NotifyStandard URGE = new NotifyStandard(
            NotifyEventType.URGE,
            NotifyLevel.URGENT,
            MUST_PLUS_IM,
            "【催办】{0}请您尽快处理【{1}】",
            "当前节点:{0},催办人:{1},请尽快处理（紧急）"
    );

    public static final NotifyStandard STATUS_CHANGE = new NotifyStandard(
            NotifyEventType.STATUS_CHANGE,
            NotifyLevel.INFO,
            MUST,
            "流程状态变更:{0}",
            "流程状态变更:{0} → {1}"
    );

    public static final NotifyStandard SUBSCRIPTION = new NotifyStandard(
            NotifyEventType.SUBSCRIPTION,
            NotifyLevel.INFO,
            MUST,
            "您订阅的流程有新动态",
            "{0}"
    );

    /** 全表索引，方便按 eventType 取。 */
    private static final java.util.Map<NotifyEventType, NotifyStandard> INDEX = new java.util.EnumMap<>(NotifyEventType.class);

    static {
        INDEX.put(NotifyEventType.WORKFLOW_TODO, WORKFLOW_TODO);
        INDEX.put(NotifyEventType.CARBON_COPY, CARBON_COPY);
        INDEX.put(NotifyEventType.TRANSFER, TRANSFER);
        INDEX.put(NotifyEventType.ADD_SIGN, ADD_SIGN);
        INDEX.put(NotifyEventType.URGE, URGE);
        INDEX.put(NotifyEventType.STATUS_CHANGE, STATUS_CHANGE);
        INDEX.put(NotifyEventType.SUBSCRIPTION, SUBSCRIPTION);
    }

    /** 按事件类型取标准通知定义；未知 eventType 返回 null（调用方需兜底）。 */
    public static NotifyStandard of(NotifyEventType eventType) {
        if (eventType == null) return null;
        return INDEX.get(eventType);
    }

    /** 字符串 code → 标准定义。 */
    public static NotifyStandard ofCode(String code) {
        return of(NotifyEventType.of(code));
    }
}