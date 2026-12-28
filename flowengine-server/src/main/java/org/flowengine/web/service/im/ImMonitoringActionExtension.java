package org.flowengine.web.service.im;

import org.flowengine.application.im.service.ImMonitoringWriteService;
import org.flowengine.web.service.ActionExecutorExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * 20261227-chenweihua：Im 会话监控写动作执行器扩展。
 *
 * <p>仅做 actionCode 精确匹配与确定性领域服务委派，实际 Redis/DB 写入在
 * {@link ImMonitoringWriteService}；权限、Policy、Schema、requestKey 幂等、
 * HITL、事件 Outbox 与调用审计全部由 Action Gateway 闸门承担。
 */
@Component
public class ImMonitoringActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of("im.monitoring.add", "im.monitoring.remove");

    private final ObjectProvider<ImMonitoringWriteService> writeServiceProvider;

    public ImMonitoringActionExtension(ObjectProvider<ImMonitoringWriteService> writeServiceProvider) {
        this.writeServiceProvider = writeServiceProvider;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        ImMonitoringWriteService service = writeServiceProvider.getIfAvailable();
        if (service == null) {
            throw new IllegalStateException("[" + actionCode + "] ImMonitoringWriteService 未装配");
        }
        Map<String, Object> a = args == null ? Map.of() : args;
        return switch (actionCode) {
            case "im.monitoring.add" -> service.applyAdd(a);
            case "im.monitoring.remove" -> service.applyRemove(a);
            default -> throw new IllegalArgumentException("[" + actionCode + "] 未支持的 IM 监控写动作");
        };
    }
}
