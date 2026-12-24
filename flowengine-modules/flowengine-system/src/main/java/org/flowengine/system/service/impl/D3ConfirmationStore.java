package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD3Confirmation;
import org.flowengine.system.mapper.SysD3ConfirmationMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 服务端 HITL 确认凭据：签发绑定到操作+资源+payload 摘要的一次性令牌，
 * 校验确认人、时效、未使用，并以条件更新原子消费防重放。AI 不可自行签发。
 */
@Service
@RequiredArgsConstructor
public class D3ConfirmationStore {

    public static final int DEFAULT_TTL_SECONDS = 300;

    private final SysD3ConfirmationMapper mapper;
    private final D3SecuritySupport security;

    /** 人工签发确认令牌；confirmation 必须由具名人工操作触发，不接受 AI 代签。 */
    @Transactional(rollbackFor = Exception.class)
    public SysD3Confirmation issue(String tenantId, String action, String aggregateType, String aggregateId,
                                   String payloadDigest, Long issuedBy, Integer ttlSeconds) {
        int ttl = ttlSeconds == null || ttlSeconds <= 0 ? DEFAULT_TTL_SECONDS : Math.min(ttlSeconds, 900);
        SysD3Confirmation row = new SysD3Confirmation();
        row.setTenantId(tenantId);
        row.setToken(security.randomToken());
        row.setAction(action);
        row.setAggregateType(aggregateType);
        row.setAggregateId(aggregateId);
        row.setPayloadDigest(payloadDigest);
        row.setIssuedBy(issuedBy);
        row.setStatus("ISSUED");
        row.setTtlSeconds(ttl);
        row.setExpiresAt(LocalDateTime.now().plusSeconds(ttl));
        row.setCreatedAt(LocalDateTime.now());
        mapper.insert(row);
        return row;
    }

    /** 原子校验并消费令牌；任何一项不符即拒绝，条件更新保证并发下仅一次成功。 */
    @Transactional(rollbackFor = Exception.class)
    public void consume(String tenantId, String token, String action, String aggregateType,
                        String aggregateId, String payloadDigest, Long actorId) {
        if (token == null || token.isBlank()) {
            throw new ServiceException("[D3_CONFIRM_REQUIRED] 高风险操作需人工确认令牌");
        }
        SysD3Confirmation row = mapper.selectOne(new LambdaQueryWrapper<SysD3Confirmation>()
                .eq(SysD3Confirmation::getTenantId, tenantId)
                .eq(SysD3Confirmation::getToken, token)
                .last("LIMIT 1"));
        if (row == null || !"ISSUED".equals(row.getStatus())) {
            throw new ServiceException("[D3_CONFIRM_INVALID] 确认令牌无效或已使用");
        }
        if (row.getExpiresAt() == null || row.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ServiceException("[D3_CONFIRM_EXPIRED] 确认令牌已过期");
        }
        if (!action.equals(row.getAction()) || !aggregateType.equals(row.getAggregateType())
                || !aggregateId.equals(row.getAggregateId()) || !payloadDigest.equals(row.getPayloadDigest())) {
            throw new ServiceException("[D3_CONFIRM_MISMATCH] 确认令牌与操作内容不一致");
        }
        if (row.getIssuedBy() != null && actorId != null && !row.getIssuedBy().equals(actorId)) {
            throw new ServiceException("[D3_CONFIRM_ACTOR_MISMATCH] 确认人与签发人不一致");
        }
        int updated = mapper.update(null, new LambdaUpdateWrapper<SysD3Confirmation>()
                .eq(SysD3Confirmation::getId, row.getId())
                .eq(SysD3Confirmation::getTenantId, tenantId)
                .eq(SysD3Confirmation::getStatus, "ISSUED")
                .set(SysD3Confirmation::getStatus, "CONSUMED")
                .set(SysD3Confirmation::getUsedAt, LocalDateTime.now()));
        if (updated != 1) {
            throw new ServiceException("[D3_CONFIRM_RACE] 确认令牌已被并发消费");
        }
    }

    /** 一次性消费回调 nonce，防重放。 */
    @Transactional(rollbackFor = Exception.class)
    public void consumeReplayNonce(String tenantId, String nonce) {
        if (nonce == null || nonce.isBlank()) {
            throw new ServiceException("[D3_NONCE_REQUIRED] 缺少回调防重放随机数");
        }
        SysD3Confirmation row = new SysD3Confirmation();
        row.setTenantId(tenantId);
        row.setToken("nonce:" + nonce);
        row.setAction("REPLAY_GUARD");
        row.setAggregateType("NONCE");
        row.setAggregateId(nonce);
        row.setStatus("CONSUMED");
        row.setCreatedAt(LocalDateTime.now());
        try {
            mapper.insert(row);
        } catch (DuplicateKeyException e) {
            throw new ServiceException("[D3_NONCE_REPLAY] 回调随机数重复，疑似重放");
        }
    }
}
