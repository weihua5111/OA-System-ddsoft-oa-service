package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskMetricDaily;
import org.flowengine.oaproject.task.domain.repository.CollabTaskMetricDailyStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskMetricDailyPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMetricDailyMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskMetricDaily 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskMetricDailyStorePortImpl implements CollabTaskMetricDailyStorePort {

    private final CollabTaskMetricDailyMapper mapper;

    @Override
    public CollabTaskMetricDaily create() {
        return new CollabTaskMetricDailyPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public CollabTaskMetricDaily selectOne(Wrapper<CollabTaskMetricDaily> queryWrapper) {
        return mapper.selectOne((Wrapper<CollabTaskMetricDailyPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskMetricDaily> selectList(Wrapper<CollabTaskMetricDaily> queryWrapper) {
        return (List<CollabTaskMetricDaily>) (List<?>) mapper.selectList((Wrapper<CollabTaskMetricDailyPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskMetricDaily entity) {
        return mapper.insert((CollabTaskMetricDailyPO) entity);
    }

    @Override
    public int updateById(CollabTaskMetricDaily entity) {
        return mapper.updateById((CollabTaskMetricDailyPO) entity);
    }
}
