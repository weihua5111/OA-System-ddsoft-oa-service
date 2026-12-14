package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.superform.mapper.SuperFormInstanceRecordMapper;
import org.flowengine.infrastructure.superform.persistence.SuperFormInstanceRecordPO;
import org.flowengine.infrastructure.superform.persistence.converter.SuperFormInstanceRecordConverter;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;
import org.flowengine.superform.domain.repository.SuperFormInstanceRecordRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 超级表单实例记录关联仓储实现（DDD Infrastructure 层）
 * <p>
 * 新增超级表单实例记录关联仓储实现。M4 super-form 批：Mapper 参数改为 infra 侧 PO，
 * 实体↔PO 经转换器全字段转换，SQL 条件逐字不变；insert/insertBatch 后按位回写雪花 ID
 * （BaseMapper.insert(Collection) 原先就地回填实体 id，口径不变）。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class SuperFormInstanceRecordRepositoryImpl implements SuperFormInstanceRecordRepository {

    private final SuperFormInstanceRecordMapper superFormInstanceRecordMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public List<SuperFormInstanceRecord> selectByInstanceAndType(Long instanceId, String bizType) {
        LambdaQueryWrapper<SuperFormInstanceRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceRecordPO::getInstanceId, instanceId)
               .eq(SuperFormInstanceRecordPO::getDelFlag, NOT_DELETED)
               .eq(bizType != null && !bizType.isBlank(), SuperFormInstanceRecordPO::getBizType, bizType)
               .orderByAsc(SuperFormInstanceRecordPO::getCreateTime);
        return SuperFormInstanceRecordConverter.toDomainList(superFormInstanceRecordMapper.selectList(wrapper));
    }

    @Override
    public List<SuperFormInstanceRecord> selectByInstanceId(Long instanceId) {
        LambdaQueryWrapper<SuperFormInstanceRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceRecordPO::getInstanceId, instanceId)
               .eq(SuperFormInstanceRecordPO::getDelFlag, NOT_DELETED)
               .orderByAsc(SuperFormInstanceRecordPO::getCreateTime);
        return SuperFormInstanceRecordConverter.toDomainList(superFormInstanceRecordMapper.selectList(wrapper));
    }

    @Override
    public List<Long> selectInstanceIdsByBizTypeAndIds(String bizType, Collection<String> bizIds) {
        if (bizType == null || bizType.isBlank() || bizIds == null || bizIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<SuperFormInstanceRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(SuperFormInstanceRecordPO::getInstanceId)
               .eq(SuperFormInstanceRecordPO::getBizType, bizType)
               .eq(SuperFormInstanceRecordPO::getDelFlag, NOT_DELETED)
               .in(SuperFormInstanceRecordPO::getBizId, bizIds);
        return superFormInstanceRecordMapper.selectList(wrapper).stream()
                .map(SuperFormInstanceRecordPO::getInstanceId)
                .distinct()
                .toList();
    }

    @Override
    public int insert(SuperFormInstanceRecord entity) {
        SuperFormInstanceRecordPO po = SuperFormInstanceRecordConverter.toPO(entity);
        int rows = superFormInstanceRecordMapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int insertBatch(List<SuperFormInstanceRecord> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<SuperFormInstanceRecordPO> pos = new ArrayList<>(entities.size());
        for (SuperFormInstanceRecord entity : entities) {
            pos.add(SuperFormInstanceRecordConverter.toPO(entity));
        }
        // BaseMapper.insert(Collection) 返回每条的 BatchResult，此处只关心写入条数
        int rows = superFormInstanceRecordMapper.insert(pos).size();
        // 与纯化前 MP 就地回填一致：按位把生成的雪花 id 写回实体（调用方已显式赋 id 时值不变）
        for (int i = 0; i < entities.size(); i++) {
            entities.get(i).setId(pos.get(i).getId());
        }
        return rows;
    }

    @Override
    public int deleteByInstanceIds(List<Long> instanceIds) {
        if (instanceIds == null || instanceIds.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<SuperFormInstanceRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(SuperFormInstanceRecordPO::getInstanceId, instanceIds)
               .eq(SuperFormInstanceRecordPO::getDelFlag, NOT_DELETED)
               .set(SuperFormInstanceRecordPO::getDelFlag, DELETED);
        int rows = superFormInstanceRecordMapper.update(null, wrapper);
        log.debug("[SuperFormInstanceRecord] 逻辑删除 {} 条关联记录, instanceIds={}", rows, instanceIds);
        return rows;
    }

    @Override
    public int deleteByInstanceAndBiz(Long instanceId, String bizType, String bizId) {
        LambdaUpdateWrapper<SuperFormInstanceRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SuperFormInstanceRecordPO::getInstanceId, instanceId)
               .eq(SuperFormInstanceRecordPO::getBizType, bizType)
               .eq(SuperFormInstanceRecordPO::getBizId, bizId)
               .eq(SuperFormInstanceRecordPO::getDelFlag, NOT_DELETED)
               .set(SuperFormInstanceRecordPO::getDelFlag, DELETED);
        return superFormInstanceRecordMapper.update(null, wrapper);
    }
}
