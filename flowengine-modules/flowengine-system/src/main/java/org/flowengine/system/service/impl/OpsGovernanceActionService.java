package org.flowengine.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysOpsActionEvent;
import org.flowengine.system.mapper.SysOpsActionEventMapper;
import org.flowengine.system.service.OpsGovernanceActionPort;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 运维 Action 治理与 AI 只读诊断实现：所有写操作权限+租户+审计。 */
@Service
@RequiredArgsConstructor
public class OpsGovernanceActionService implements OpsGovernanceActionPort {

    private final SysOpsActionEventMapper eventMapper;

    @Override
    public void forceLogout(String tokenId) {
        requirePermission("monitor:online:forceLogout");
        if (tokenId == null || tokenId.isBlank()) {
            throw new ServiceException("tokenId 不能为空");
        }
        try {
            StpUtil.kickoutByTokenValue(tokenId);
            audit("online.forceLogout", mask(tokenId), "SUCCESS", "{}");
        } catch (Exception e) {
            audit("online.forceLogout", mask(tokenId), "FAILED", "{}");
            throw e;
        }
    }

    @Override
    public Map<String, Object> diagnose() {
        requirePermission("monitor:online:list");
        Map<String, Object> result = new LinkedHashMap<>();
        MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
        long usedMb = memory.getHeapMemoryUsage().getUsed() / 1024 / 1024;
        long maxMb = memory.getHeapMemoryUsage().getMax() / 1024 / 1024;
        int online = 0;
        try {
            Collection<String> keys = RedisUtils.keys(
                org.flowengine.common.core.constant.CacheConstants.ONLINE_TOKEN_KEY + "*");
            online = keys == null ? 0 : keys.size();
        } catch (Exception ignored) {
            result.put("redis", "unavailable");
        }
        result.put("service", "flowengine-oa");
        result.put("heapUsedMb", usedMb);
        result.put("heapMaxMb", maxMb);
        result.put("onlineUsers", online);
        result.put("uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
        List<String> suggestions = new ArrayList<>();
        if (maxMb > 0 && usedMb * 100 / maxMb > 80) {
            suggestions.add("JVM 堆使用率超过 80%，建议检查缓存与慢查询");
        }
        if (online > 10000) {
            suggestions.add("在线会话超过 10000，建议核查异常登录或扩容");
        }
        result.put("suggestions", suggestions);
        result.put("readOnly", true);
        audit("ops.diagnose", "runtime", "SUCCESS", "{}");
        return result;
    }

    @Override
    public List<Map<String, Object>> listAuditEvents() {
        requirePermission("monitor:online:list");
        return eventMapper.selectList(new LambdaQueryWrapper<SysOpsActionEvent>()
                .orderByDesc(SysOpsActionEvent::getOccurredAt)
                .last("limit 100"))
            .stream().map(e -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("eventId", e.getEventId());
                m.put("action", e.getAction());
                m.put("target", e.getTarget());
                m.put("actorId", e.getActorId());
                m.put("result", e.getResult());
                m.put("occurredAt", e.getOccurredAt() == null ? null : e.getOccurredAt().toString());
                return m;
            }).toList();
    }

    private void audit(String action, String target, String result, String detail) {
        SysOpsActionEvent e = new SysOpsActionEvent();
        e.setTenantId(TenantIsolationGuard.requireTenantId());
        e.setAction(action);
        e.setTarget(target);
        e.setActorId(safeUserId());
        e.setResult(result);
        e.setDetail(detail);
        e.setOccurredAt(LocalDateTime.now());
        eventMapper.insert(e);
    }

    private void requirePermission(String permission) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("未登录用户不能执行运维操作");
        }
        if (!LoginHelper.isSuperAdmin(user.getUserId())) {
            if (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission)) {
                throw new ServiceException("[OPS_FORBIDDEN] 缺少权限: " + permission);
            }
        }
        TenantIsolationGuard.requireTenantId();
    }

    private Long safeUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private String mask(String token) {
        return token.length() <= 8 ? "***" : token.substring(0, 6) + "***";
    }
}