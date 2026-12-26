package org.flowengine.web.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.system.domain.bo.SysNoticeBo;
import org.flowengine.system.service.D2WorkbenchActionPort;
import org.flowengine.system.service.NoticeGovernanceActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 工作台布局与公告发布（workbench.layout.* / notice.publish）Action 执行扩展。
 *
 * <p>全部委派既有确定性领域服务：{@link D2WorkbenchActionPort}（sys_workbench_layout 双轨投影）、
 * {@link HomeDashboardAppService}（权限内卡片数据源）、{@link NoticeGovernanceActionPort}（sys_notice 发布与
 * NoticePublished 事件），不在本类拼接任何业务 SQL。
 */
@Component
public class WorkbenchNoticeActionExtension implements ActionExecutorExtension {

    private static final Set<String> ACTIONS = Set.of(
            "workbench.layout.cards", "workbench.layout.save", "workbench.layout.pin", "notice.publish");

    private final ObjectProvider<D2WorkbenchActionPort> workbenchPorts;
    private final ObjectProvider<HomeDashboardAppService> homeDashboard;
    private final ObjectProvider<NoticeGovernanceActionPort> noticeGovernance;
    private final ObjectMapper objectMapper;

    public WorkbenchNoticeActionExtension(ObjectProvider<D2WorkbenchActionPort> workbenchPorts,
                                          ObjectProvider<HomeDashboardAppService> homeDashboard,
                                          ObjectProvider<NoticeGovernanceActionPort> noticeGovernance,
                                          ObjectMapper objectMapper) {
        this.workbenchPorts = workbenchPorts;
        this.homeDashboard = homeDashboard;
        this.noticeGovernance = noticeGovernance;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && ACTIONS.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        return switch (actionCode) {
            case "workbench.layout.cards" -> {
                HomeDashboardAppService dashboard = homeDashboard.getIfAvailable();
                if (dashboard == null) {
                    throw new IllegalStateException("[workbench.layout.cards] HomeDashboardAppService 未装配");
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("cards", dashboard.getQuickAppList());
                yield out;
            }
            case "workbench.layout.save" -> {
                String viewMode = optText(a.get("viewMode"));
                yield requireWorkbench(actionCode).applyAiView(
                        viewMode == null ? "AI" : viewMode, cardsJson(actionCode, a), requestKey(actionCode, a));
            }
            case "workbench.layout.pin" ->
                    requireWorkbench(actionCode).pin(cardsJson(actionCode, a), requestKey(actionCode, a));
            case "notice.publish" -> publishNotice(a);
            default -> throw new IllegalStateException(
                    "[ACTION_EXECUTOR_NOT_WIRED] 未支持的扩展动作: " + actionCode);
        };
    }

    private D2WorkbenchActionPort requireWorkbench(String actionCode) {
        D2WorkbenchActionPort port = workbenchPorts.getIfAvailable();
        if (port == null) {
            throw new IllegalStateException("[" + actionCode + "] D2WorkbenchActionPort 未装配");
        }
        return port;
    }

    private Map<String, Object> publishNotice(Map<String, Object> a) {
        NoticeGovernanceActionPort port = noticeGovernance.getIfAvailable();
        if (port == null) {
            throw new IllegalStateException("[notice.publish] NoticeGovernanceActionPort 未装配");
        }
        String title = optText(a.get("noticeTitle"));
        if (title == null) {
            title = optText(a.get("title"));
        }
        if (title == null) {
            throw new IllegalArgumentException("[notice.publish] 缺少必填参数: noticeTitle");
        }
        String content = optText(a.get("noticeContent"));
        if (content == null) {
            content = optText(a.get("content"));
        }
        String noticeType = optText(a.get("noticeType"));
        String status = optText(a.get("status"));
        SysNoticeBo bo = new SysNoticeBo();
        bo.setNoticeTitle(title);
        bo.setNoticeType(noticeType == null ? "2" : noticeType);
        bo.setNoticeContent(content);
        bo.setStatus(status == null ? "0" : status);
        bo.setRemark(optText(a.get("remark")));
        // AI 不能自动发布公告：经 Action 网关 requires_confirmation/HITL 人工确认后以人工确认态执行。
        int rows = port.publish(bo, false);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rows", rows);
        out.put("noticeTitle", bo.getNoticeTitle());
        out.put("noticeType", bo.getNoticeType());
        out.put("status", bo.getStatus());
        out.put("event", "NoticePublished");
        return out;
    }

    private String cardsJson(String actionCode, Map<String, Object> a) {
        Object cards = a.get("cards");
        if (cards == null) {
            return "[]";
        }
        if (cards instanceof String s) {
            return s.isBlank() ? "[]" : s;
        }
        try {
            return objectMapper.writeValueAsString(cards);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("[" + actionCode + "] cards 无法序列化为 JSON 数组");
        }
    }

    private static String requestKey(String actionCode, Map<String, Object> a) {
        String key = optText(a.get("requestKey"));
        return key == null ? "ext:" + actionCode + ":" + UUID.randomUUID() : key;
    }

    private static String optText(Object value) {
        if (value == null) {
            return null;
        }
        String s = String.valueOf(value).trim();
        return s.isEmpty() ? null : s;
    }
}
