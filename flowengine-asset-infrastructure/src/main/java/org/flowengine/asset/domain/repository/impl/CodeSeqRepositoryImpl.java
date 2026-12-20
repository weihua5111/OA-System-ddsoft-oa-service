package org.flowengine.asset.domain.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.CodeSeq;
import org.flowengine.asset.domain.model.repository.CodeSeqRepository;
import org.flowengine.asset.domain.service.CodeSeqPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.infrastructure.asset.mapper.CodeSeqMapper;
import org.flowengine.infrastructure.asset.persistence.CodeSeqPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 号段预占。20261219-chenweihua：先原子 UPDATE，冲突时补插号段行再重试，
 * 整个过程不使用 synchronized（虚拟线程会被 pin 住载体线程）。
 * 补插走 ON CONFLICT DO NOTHING，不能捕获 DuplicateKeyException —— PG 唯一键冲突
 * 会把整个事务标记为 aborted，捕获后同一事务内的重试 UPDATE 依然失败。
 */
@Repository
@RequiredArgsConstructor
public class CodeSeqRepositoryImpl implements CodeSeqRepository {

    private final CodeSeqMapper mapper;

    @Override
    public long nextValue(CodeSeq seed) {
        for (int attempt = 0; attempt < CodeSeqPolicy.MAX_RETRIES; attempt++) {
            int affected = mapper.nextCode(seed.getTenantId(), seed.getScopeKey(), seed.getMaxValue());
            if (affected > 0) {
                Long current = mapper.currentValue(seed.getTenantId(), seed.getScopeKey());
                if (current == null) {
                    throw new ServiceException("[ASSET_007] 号段更新成功但读不到当前值");
                }
                return current;
            }
            insertSequence(seed);
        }
        throw new ServiceException("[ASSET_008] 号段预占失败：并发冲突超过 "
                + CodeSeqPolicy.MAX_RETRIES + " 次");
    }

    private void insertSequence(CodeSeq seed) {
        CodeSeqPO po = PoBridge.toPo(seed, CodeSeqPO.class);
        // 自定义 ON CONFLICT SQL 不走 MyBatis-Plus 的 ASSIGN_ID 自动填充，显式生成雪花 ID。
        po.setId(SnowflakeIdUtils.nextId());
        po.setDelFlag("0");
        po.setRevision(0);
        po.setCreateTime(LocalDateTime.now());
        // 冲突由数据库吞掉，事务保持可用；下一轮 UPDATE 自然拿到已建好的号段行。
        mapper.insertIfAbsent(po);
    }
}
