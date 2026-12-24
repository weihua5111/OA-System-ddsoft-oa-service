package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
import org.flowengine.system.service.D2CollabTaskLifecycleActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** D2-02-01 真双轨：闸门 + 幂等 + 委派既有领域服务 + AI 侧投影审计，业务状态零自建。 */
@Service
@RequiredArgsConstructor
public class D2CollabTaskLifecycleActionService implements D2CollabTaskLifecycleActionPort {

    private static final String PERM_LIST = "task:task:edit";
    private static final String PERM_SAVE = "task:task:add";
    private static final String ACTION = "collab.task.create";
    private static final String EVENT = "D2CollabTaskTransitioned";

    private final SysD2AiProjectionMapper projectionMapper;
    private final D2ActionSupport support;

    @Override
    public List<SysD2AiProjection> query(String status) {
        String tenantId = support.requirePermission(PERM_LIST);
        return projectionMapper.selectList(new LambdaQueryWrapper<SysD2AiProjection>()
                .eq(SysD2AiProjection::getTenantId, tenantId)
                .eq(SysD2AiProjection::getAction, ACTION)
                .eq(status != null && !status.isBlank(), SysD2AiProjection::getStatus, status)
                .orderByDesc(SysD2AiProjection::getCreatedAt));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> save(String bizKey, String payloadJson, String requestKey) {
        String tenantId = support.requirePermission(PERM_SAVE);
        SysD2AiProjection replay = support.findReplay(tenantId, requestKey);
        if (replay != null) return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        support.requireNonBlank(bizKey, "D2_BIZ_KEY_REQUIRED", "业务标识不能为空");
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("bizKey", bizKey);
        args.put("payloadJson", payloadJson);
        Map<String, Object> delegated = support.delegate(ACTION, tenantId, support.actorId(), args);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION, bizKey,
                support.writeJson(delegated), requestKey);
        support.appendEvent(EVENT, "D2CollabTaskLifecycle", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION, "bizRef", bizKey, "dualTrack", true));
        return support.result(delegated, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createTask(String title, String description, String requestKey) {
        String tenantId = support.requirePermission(PERM_SAVE);
        SysD2AiProjection replay = support.findReplay(tenantId, requestKey);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        support.requireNonBlank(title, "D2_TASK_TITLE_REQUIRED", "任务标题不能为空");
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", title); args.put("description", description);
        args.put("requestKey", requestKey);
        Map<String, Object> delegated = support.delegate(ACTION, tenantId, support.actorId(), args);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION, title,
                support.writeJson(delegated), requestKey);
        support.appendEvent(EVENT, "D2CollabTaskLifecycle", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION, "bizRef", title, "dualTrack", true));
        return support.result(delegated, row, false);
    }
}
