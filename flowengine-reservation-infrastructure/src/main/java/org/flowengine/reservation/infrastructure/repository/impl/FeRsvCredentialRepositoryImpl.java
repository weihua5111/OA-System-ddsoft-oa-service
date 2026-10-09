package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvCredential;
import org.flowengine.reservation.domain.repository.FeRsvCredentialRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvCredentialMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvCredentialConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvCredentialPO;

/**
 * 数字凭证仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件 + 显式逻辑删除（与 Portal 同约定，不依赖 @TableLogic）。
 * 条件更新直接透传 Mapper XML 的谓词方法，应用层不拼并发条件。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvCredentialRepositoryImpl implements FeRsvCredentialRepository {

    private final FeRsvCredentialMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public FeRsvCredential selectById(Long id) {
        if (id == null) {
            return null;
        }
        return FeRsvCredentialConverter.toDomain(mapper.selectOne(new LambdaQueryWrapper<FeRsvCredentialPO>()
                .eq(FeRsvCredentialPO::getId, id)
                .eq(FeRsvCredentialPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1")));
    }

    @Override
    public FeRsvCredential selectByOrder(Long orderId) {
        if (orderId == null) {
            return null;
        }
        return FeRsvCredentialConverter.toDomain(mapper.selectOne(new LambdaQueryWrapper<FeRsvCredentialPO>()
                .eq(FeRsvCredentialPO::getOrderId, orderId)
                .eq(FeRsvCredentialPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeRsvCredentialPO::getCreateTime)
                .last("LIMIT 1")));
    }

    @Override
    public FeRsvCredential selectByToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return FeRsvCredentialConverter.toDomain(mapper.selectOne(new LambdaQueryWrapper<FeRsvCredentialPO>()
                .eq(FeRsvCredentialPO::getToken, token)
                .eq(FeRsvCredentialPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1")));
    }

    @Override
    public FeRsvCredential selectByDynamicToken(String dynamicToken) {
        if (dynamicToken == null || dynamicToken.isBlank()) {
            return null;
        }
        return FeRsvCredentialConverter.toDomain(mapper.selectOne(new LambdaQueryWrapper<FeRsvCredentialPO>()
                .eq(FeRsvCredentialPO::getDynamicToken, dynamicToken)
                .eq(FeRsvCredentialPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1")));
    }

    @Override
    public int insert(FeRsvCredential credential) {
        return mapper.insert(FeRsvCredentialConverter.toPO(credential));
    }

    @Override
    public int rotateDynamicToken(Long id, Integer oldVersion, String newDynamicToken,
                                  String newQrUrl, LocalDateTime newExpireAt) {
        return mapper.rotateDynamicToken(id, oldVersion, newDynamicToken, newQrUrl, newExpireAt);
    }

    @Override
    public int consumeOnce(Long id, Long gateId, Integer version) {
        return mapper.consumeOnce(id, gateId, version);
    }

    @Override
    public int revoke(Long id, String reason, Long updateBy, Integer version) {
        return mapper.revoke(id, reason, updateBy, version);
    }

    @Override
    public int expireOverdue(LocalDateTime now) {
        return mapper.expireOverdue(now);
    }

    @Override
    public int update(FeRsvCredential credential) {
        return mapper.updateById(FeRsvCredentialConverter.toPO(credential));
    }

    @Override
    public List<FeRsvCredential> listByOrder(Long orderId) {
        return mapper.selectList(new LambdaQueryWrapper<FeRsvCredentialPO>()
                .eq(FeRsvCredentialPO::getOrderId, orderId)
                .eq(FeRsvCredentialPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeRsvCredentialPO::getCreateTime)).stream().map(FeRsvCredentialConverter::toDomain).toList();
    }
}
