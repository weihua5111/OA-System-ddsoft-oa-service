package org.flowengine.community.infrastructure.oa.repository.impl;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.TaskTeamWorkerRepository;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskTeamWorkerMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskTeamWorkerPO;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 任务参与人仓储实现
 */
@Repository
@RequiredArgsConstructor
public class TaskTeamWorkerRepositoryImpl implements TaskTeamWorkerRepository {

    private final OaTaskTeamWorkerMapper mapper;

    @Override
    public List<Map<String, Object>> selectListByTask(String taskId) {
        return mapper.selectTaskWorkers(taskId).stream()
                .map(BeanUtil::beanToMap).collect(Collectors.toList());
    }

    @Override
    public Optional<Map<String, Object>> findById(String id) {
        OaTaskTeamWorkerPO po = mapper.selectById(id);
        return po == null ? Optional.empty() : Optional.of(BeanUtil.beanToMap(po));
    }

    @Override
    public void insert(Map<String, Object> data) {
        OaTaskTeamWorkerPO po = BeanUtil.mapToBean(data, OaTaskTeamWorkerPO.class, false);
        mapper.insert(po);
    }

    @Override
    public void updateById(Map<String, Object> data) {
        OaTaskTeamWorkerPO po = BeanUtil.mapToBean(data, OaTaskTeamWorkerPO.class, false);
        mapper.updateById(po);
    }

    @Override
    public void deleteById(String id) {
        mapper.deleteById(id);
    }
}