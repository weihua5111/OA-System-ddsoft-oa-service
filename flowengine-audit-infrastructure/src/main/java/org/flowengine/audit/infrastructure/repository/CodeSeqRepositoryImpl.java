package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.repository.CodeSeqRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditCodeSeqDO;
import org.flowengine.audit.infrastructure.mapper.AuditCodeSeqMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

/**
 * 编码序列仓储实现：先按 (prefix, period) 做条件自增；无行则插入种子行（值 1），
 * 并发插入撞唯一键时回退到自增，保证同一租户同一前缀同一期间编号严格递增且不重复。
 */
@Repository("auditCodeSeqRepositoryImpl")
@RequiredArgsConstructor
public class CodeSeqRepositoryImpl implements CodeSeqRepository {

    private final AuditCodeSeqMapper mapper;

    @Override
    public int nextVal(String prefix, String period) {
        if (mapper.bump(prefix, period) == 0) {
            AuditCodeSeqDO seed = new AuditCodeSeqDO();
            seed.setCodePrefix(prefix);
            seed.setPeriod(period);
            seed.setCurrentVal(1);
            try {
                mapper.insert(seed);
                return 1;
            } catch (DuplicateKeyException raced) {
                mapper.bump(prefix, period);
            }
        }
        AuditCodeSeqDO current = mapper.selectOne(Wrappers.<AuditCodeSeqDO>lambdaQuery()
                .eq(AuditCodeSeqDO::getCodePrefix, prefix)
                .eq(AuditCodeSeqDO::getPeriod, period)
                .last("LIMIT 1"));
        return current == null || current.getCurrentVal() == null ? 1 : current.getCurrentVal();
    }
}