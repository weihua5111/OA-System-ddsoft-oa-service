package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskReportDef;
import org.flowengine.oaproject.task.domain.repository.CollabTaskReportDefStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReportDefPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskReportDefMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskReportDef 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskReportDefStorePortImpl implements CollabTaskReportDefStorePort {

    private final CollabTaskReportDefMapper mapper;

    @Override
    public CollabTaskReportDef create() {
        return new CollabTaskReportDefPO();
    }

    @Override
    public CollabTaskReportDef selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskReportDef> selectList(Wrapper<CollabTaskReportDef> queryWrapper) {
        return (List<CollabTaskReportDef>) (List<?>) mapper.selectList((Wrapper<CollabTaskReportDefPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskReportDef entity) {
        return mapper.insert((CollabTaskReportDefPO) entity);
    }

    @Override
    public int updateById(CollabTaskReportDef entity) {
        return mapper.updateById((CollabTaskReportDefPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
