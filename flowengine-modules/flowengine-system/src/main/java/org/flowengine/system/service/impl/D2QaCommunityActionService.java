package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
import org.flowengine.system.service.D2QaCommunityActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** D2-10-01 真双轨：闸门 + 幂等 + 委派既有领域服务 + AI 侧投影审计，业务状态零自建。 */
@Service
@RequiredArgsConstructor
public class D2QaCommunityActionService implements D2QaCommunityActionPort {

    private static final String PERM_LIST = "answer:question:list";
    private static final String PERM_SAVE = "answer:question:publish";
    private static final String ACTION = "qa.ai.answer";
    private static final String EVENT = "D2QaAiAnswerDrafted";
    private static final Pattern UNSAFE = Pattern.compile("(?is)<\\s*script\\b|javascript\\s*:|\\bon[a-z]+\\s*=");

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
        support.appendEvent(EVENT, "D2QaPost", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION, "bizRef", bizKey, "dualTrack", true));
        return support.result(delegated, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> aiAnswer(String title, String content, Long categoryId, String requestKey) {
        String tenantId = support.requirePermission(PERM_SAVE);
        SysD2AiProjection replay = support.findReplay(tenantId, requestKey);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        if (content != null && UNSAFE.matcher(content).find()) throw new ServiceException("[D2_QA_CONTENT_UNSAFE] 内容包含不安全片段");
        if (categoryId == null) throw new ServiceException("[D2_QA_CATEGORY_REQUIRED] 请选择问题分类");
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", title); args.put("content", content); args.put("categoryId", categoryId);
        args.put("requestKey", requestKey);
        Map<String, Object> delegated = support.delegate(ACTION, tenantId, support.actorId(), args);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION, title,
                support.writeJson(delegated), requestKey);
        support.appendEvent(EVENT, "D2QaPost", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION, "bizRef", title, "dualTrack", true));
        return support.result(delegated, row, false);
    }
}
