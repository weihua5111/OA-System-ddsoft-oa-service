package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.superform.mapper.SuperFormInstanceLogMapper;
import org.flowengine.infrastructure.superform.persistence.SuperFormInstanceLogPO;
import org.flowengine.infrastructure.superform.persistence.converter.SuperFormInstanceLogConverter;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceLog;
import org.flowengine.superform.domain.repository.SuperFormInstanceLogRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 超级表单实例操作日志仓储实现（DDD Infrastructure 层）
 * <p>
 * 新增操作日志仓储实现。M4 super-form 批：Mapper 参数改为 infra 侧 PO，实体↔PO 经
 * 转换器全字段转换，SQL 条件（含 LIMIT/OFFSET last 子句）逐字不变；insert 后回写雪花 ID。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class SuperFormInstanceLogRepositoryImpl implements SuperFormInstanceLogRepository {

    private final SuperFormInstanceLogMapper superFormInstanceLogMapper;

    @Override
    public List<SuperFormInstanceLog> selectPageByInstanceId(int offset, int limit, Long instanceId) {
        LambdaQueryWrapper<SuperFormInstanceLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceLogPO::getInstanceId, instanceId)
               .orderByDesc(SuperFormInstanceLogPO::getCreateTime)
               .last("LIMIT " + Math.max(limit, 1) + " OFFSET " + Math.max(offset, 0));
        return SuperFormInstanceLogConverter.toDomainList(superFormInstanceLogMapper.selectList(wrapper));
    }

    @Override
    public long countByInstanceId(Long instanceId) {
        LambdaQueryWrapper<SuperFormInstanceLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceLogPO::getInstanceId, instanceId);
        return superFormInstanceLogMapper.selectCount(wrapper);
    }

    @Override
    public int insert(SuperFormInstanceLog entity) {
        SuperFormInstanceLogPO po = SuperFormInstanceLogConverter.toPO(entity);
        int rows = superFormInstanceLogMapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }
}
