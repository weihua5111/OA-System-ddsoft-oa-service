package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskRisk;
import org.flowengine.oaproject.task.domain.repository.CollabTaskRiskStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRiskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskRiskMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskRisk 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskRiskStorePortImpl implements CollabTaskRiskStorePort {

    private final CollabTaskRiskMapper mapper;

    @Override
    public CollabTaskRisk create() {
        return new CollabTaskRiskPO();
    }

    @Override
    public CollabTaskRisk selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskRisk> selectList(Wrapper<CollabTaskRisk> queryWrapper) {
        return (List<CollabTaskRisk>) (List<?>) mapper.selectList((Wrapper<CollabTaskRiskPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends IPage<CollabTaskRisk>> E selectPage(E page, Wrapper<CollabTaskRisk> queryWrapper) {
        return (E) (Object) mapper.selectPage((IPage<CollabTaskRiskPO>) (IPage<?>) page, (Wrapper<CollabTaskRiskPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskRisk entity) {
        return mapper.insert((CollabTaskRiskPO) entity);
    }

    @Override
    public int updateById(CollabTaskRisk entity) {
        return mapper.updateById((CollabTaskRiskPO) entity);
    }
}
