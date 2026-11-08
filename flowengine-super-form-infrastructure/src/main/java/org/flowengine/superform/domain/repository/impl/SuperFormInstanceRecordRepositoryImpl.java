package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.superform.mapper.SuperFormInstanceRecordMapper;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;
import org.flowengine.superform.domain.repository.SuperFormInstanceRecordRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 超级表单实例记录关联仓储实现（DDD Infrastructure 层）
 * <p>
 * 20261108-chenweihua：新增超级表单实例记录关联仓储实现。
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
        LambdaQueryWrapper<SuperFormInstanceRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceRecord::getInstanceId, instanceId)
               .eq(SuperFormInstanceRecord::getDelFlag, NOT_DELETED)
               .eq(bizType != null && !bizType.isBlank(), SuperFormInstanceRecord::getBizType, bizType)
               .orderByAsc(SuperFormInstanceRecord::getCreateTime);
        return superFormInstanceRecordMapper.selectList(wrapper);
    }

    @Override
    public List<SuperFormInstanceRecord> selectByInstanceId(Long instanceId) {
        LambdaQueryWrapper<SuperFormInstanceRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceRecord::getInstanceId, instanceId)
               .eq(SuperFormInstanceRecord::getDelFlag, NOT_DELETED)
               .orderByAsc(SuperFormInstanceRecord::getCreateTime);
        return superFormInstanceRecordMapper.selectList(wrapper);
    }

    @Override
    public List<Long> selectInstanceIdsByBizTypeAndIds(String bizType, Collection<String> bizIds) {
        if (bizType == null || bizType.isBlank() || bizIds == null || bizIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<SuperFormInstanceRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(SuperFormInstanceRecord::getInstanceId)
               .eq(SuperFormInstanceRecord::getBizType, bizType)
               .eq(SuperFormInstanceRecord::getDelFlag, NOT_DELETED)
               .in(SuperFormInstanceRecord::getBizId, bizIds);
        return superFormInstanceRecordMapper.selectList(wrapper).stream()
                .map(SuperFormInstanceRecord::getInstanceId)
                .distinct()
                .toList();
    }

    @Override
    public int insert(SuperFormInstanceRecord entity) {
        return superFormInstanceRecordMapper.insert(entity);
    }

    @Override
    public int insertBatch(List<SuperFormInstanceRecord> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        // BaseMapper.insert(Collection) 返回每条的 BatchResult，此处只关心写入条数
        return superFormInstanceRecordMapper.insert(entities).size();
    }

    @Override
    public int deleteByInstanceIds(List<Long> instanceIds) {
        if (instanceIds == null || instanceIds.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<SuperFormInstanceRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(SuperFormInstanceRecord::getInstanceId, instanceIds)
               .eq(SuperFormInstanceRecord::getDelFlag, NOT_DELETED)
               .set(SuperFormInstanceRecord::getDelFlag, DELETED);
        int rows = superFormInstanceRecordMapper.update(null, wrapper);
        log.debug("[SuperFormInstanceRecord] 逻辑删除 {} 条关联记录, instanceIds={}", rows, instanceIds);
        return rows;
    }

    @Override
    public int deleteByInstanceAndBiz(Long instanceId, String bizType, String bizId) {
        LambdaUpdateWrapper<SuperFormInstanceRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SuperFormInstanceRecord::getInstanceId, instanceId)
               .eq(SuperFormInstanceRecord::getBizType, bizType)
               .eq(SuperFormInstanceRecord::getBizId, bizId)
               .eq(SuperFormInstanceRecord::getDelFlag, NOT_DELETED)
               .set(SuperFormInstanceRecord::getDelFlag, DELETED);
        return superFormInstanceRecordMapper.update(null, wrapper);
    }
}
