package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskReport;
import org.flowengine.oaproject.task.domain.repository.CollabTaskReportStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReportPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskReportMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskReport 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskReportStorePortImpl implements CollabTaskReportStorePort {

    private final CollabTaskReportMapper mapper;

    @Override
    public CollabTaskReport create() {
        return new CollabTaskReportPO();
    }

    @Override
    public CollabTaskReport selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskReport> selectList(Wrapper<CollabTaskReport> queryWrapper) {
        return (List<CollabTaskReport>) (List<?>) mapper.selectList((Wrapper<CollabTaskReportPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public long selectCount(Wrapper<CollabTaskReport> queryWrapper) {
        return mapper.selectCount((Wrapper<CollabTaskReportPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskReport entity) {
        return mapper.insert((CollabTaskReportPO) entity);
    }

    @Override
    public int updateById(CollabTaskReport entity) {
        return mapper.updateById((CollabTaskReportPO) entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int update(CollabTaskReport entity, Wrapper<CollabTaskReport> updateWrapper) {
        return mapper.update((CollabTaskReportPO) entity, (Wrapper<CollabTaskReportPO>) (Wrapper<?>) updateWrapper);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
