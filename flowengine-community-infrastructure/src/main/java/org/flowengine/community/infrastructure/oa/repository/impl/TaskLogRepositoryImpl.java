package org.flowengine.community.infrastructure.oa.repository.impl;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.TaskLogRepository;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskLogMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskLogPO;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 任务日志仓储实现
 */
@Repository
@RequiredArgsConstructor
public class TaskLogRepositoryImpl implements TaskLogRepository {

    private final OaTaskLogMapper logMapper;

    @Override
    public List<Map<String, Object>> selectListByTask(String taskId) {
        return logMapper.selectTaskLogList(taskId).stream()
                .map(BeanUtil::beanToMap).collect(Collectors.toList());
    }

    @Override
    public Optional<Map<String, Object>> findById(String id) {
        OaTaskLogPO po = logMapper.selectById(id);
        return po == null ? Optional.empty() : Optional.of(BeanUtil.beanToMap(po));
    }

    @Override
    public void insert(Map<String, Object> data) {
        OaTaskLogPO po = BeanUtil.mapToBean(data, OaTaskLogPO.class, false);
        logMapper.insert(po);
    }

    @Override
    public void updateById(Map<String, Object> data) {
        OaTaskLogPO po = BeanUtil.mapToBean(data, OaTaskLogPO.class, false);
        logMapper.updateById(po);
    }

    @Override
    public void deleteById(String id) {
        logMapper.deleteById(id);
    }
}