package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.superform.mapper.SuperFormInstanceLogMapper;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceLog;
import org.flowengine.superform.domain.repository.SuperFormInstanceLogRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 超级表单实例操作日志仓储实现（DDD Infrastructure 层）
 * <p>
 * 20261108-chenweihua：新增操作日志仓储实现。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class SuperFormInstanceLogRepositoryImpl implements SuperFormInstanceLogRepository {

    private final SuperFormInstanceLogMapper superFormInstanceLogMapper;

    @Override
    public List<SuperFormInstanceLog> selectPageByInstanceId(int offset, int limit, Long instanceId) {
        LambdaQueryWrapper<SuperFormInstanceLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceLog::getInstanceId, instanceId)
               .orderByDesc(SuperFormInstanceLog::getCreateTime)
               .last("LIMIT " + Math.max(limit, 1) + " OFFSET " + Math.max(offset, 0));
        return superFormInstanceLogMapper.selectList(wrapper);
    }

    @Override
    public long countByInstanceId(Long instanceId) {
        LambdaQueryWrapper<SuperFormInstanceLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceLog::getInstanceId, instanceId);
        return superFormInstanceLogMapper.selectCount(wrapper);
    }

    @Override
    public int insert(SuperFormInstanceLog entity) {
        return superFormInstanceLogMapper.insert(entity);
    }
}
