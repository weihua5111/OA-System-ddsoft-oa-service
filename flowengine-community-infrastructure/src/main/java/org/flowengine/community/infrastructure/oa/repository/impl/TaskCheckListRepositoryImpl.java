package org.flowengine.community.infrastructure.oa.repository.impl;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.TaskCheckListRepository;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskCheckListMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskCheckListPO;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 任务检查项仓储实现
 */
@Repository
@RequiredArgsConstructor
public class TaskCheckListRepositoryImpl implements TaskCheckListRepository {

    private final OaTaskCheckListMapper mapper;

    @Override
    public List<Map<String, Object>> selectListByTask(String taskId) {
        return mapper.selectCheckListByTaskId(taskId).stream()
                .map(BeanUtil::beanToMap).collect(Collectors.toList());
    }

    @Override
    public Optional<Map<String, Object>> findById(String id) {
        OaTaskCheckListPO po = mapper.selectById(id);
        return po == null ? Optional.empty() : Optional.of(BeanUtil.beanToMap(po));
    }

    @Override
    public void insert(Map<String, Object> data) {
        OaTaskCheckListPO po = BeanUtil.mapToBean(data, OaTaskCheckListPO.class, false);
        mapper.insert(po);
    }

    @Override
    public void updateById(Map<String, Object> data) {
        OaTaskCheckListPO po = BeanUtil.mapToBean(data, OaTaskCheckListPO.class, false);
        mapper.updateById(po);
    }

    @Override
    public void deleteById(String id) {
        mapper.deleteById(id);
    }
}