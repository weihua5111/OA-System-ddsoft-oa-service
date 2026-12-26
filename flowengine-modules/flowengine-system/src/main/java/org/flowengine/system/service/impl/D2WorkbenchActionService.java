package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
import org.flowengine.system.service.D2WorkbenchActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** D2-01-01 真双轨：闸门 + 幂等 + 委派既有领域服务 + AI 侧投影审计，业务状态零自建。 */
@Service
@RequiredArgsConstructor
public class D2WorkbenchActionService implements D2WorkbenchActionPort {

    private static final String PERM_LIST = "portal:layout:query";
    private static final String PERM_SAVE = "portal:layout:edit";
    private static final String ACTION = "workbench.layout.save";
    private static final String EVENT = "WorkbenchLayoutSaved";
    private static final String ACTION_PIN = "workbench.layout.pin";
    private static final String EVENT_PIN = "WorkbenchAiViewPinned";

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
        support.appendEvent(EVENT, "WorkbenchLayout", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION, "bizRef", bizKey, "dualTrack", true));
        return support.result(delegated, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> applyAiView(String viewMode, String cardsJson, String requestKey) {
        String tenantId = support.requirePermission(PERM_SAVE);
        SysD2AiProjection replay = support.findReplay(tenantId, requestKey);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        if (!support.isValidJson(cardsJson)) throw new ServiceException("[D2_WORKBENCH_CARDS_INVALID] 卡片配置不是合法 JSON");
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("viewMode", viewMode); args.put("cardsJson", cardsJson); args.put("isDefault", "1");
        args.put("requestKey", requestKey);
        Map<String, Object> delegated = support.delegate(ACTION, tenantId, support.actorId(), args);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION, viewMode,
                support.writeJson(delegated), requestKey);
        support.appendEvent(EVENT, "WorkbenchLayout", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION, "bizRef", viewMode, "dualTrack", true));
        return support.result(delegated, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> pin(String cardsJson, String requestKey) {
        String tenantId = support.requirePermission(PERM_SAVE);
        SysD2AiProjection replay = support.findReplay(tenantId, requestKey);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        if (!support.isValidJson(cardsJson)) {
            throw new ServiceException("[D2_WORKBENCH_CARDS_INVALID] 卡片配置不是合法 JSON");
        }
        // 固定为传统卡片视图：复用既有 workbench.layout.save 委派链路（D2BusinessDelegate 只识别该动作码），
        // 投影动作与事件按 pin 语义单独记账。
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("viewMode", "CLASSIC");
        args.put("cardsJson", cardsJson);
        args.put("isDefault", "1");
        args.put("requestKey", requestKey);
        Map<String, Object> delegated = support.delegate(ACTION, tenantId, support.actorId(), args);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION_PIN, "CLASSIC",
                support.writeJson(delegated), requestKey);
        support.appendEvent(EVENT_PIN, "WorkbenchLayout", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION_PIN, "bizRef", "CLASSIC", "dualTrack", true));
        return support.result(delegated, row, false);
    }
}
