package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskTemplate;
import org.flowengine.oaproject.task.domain.repository.CollabTaskTemplateStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskTemplatePO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskTemplateMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskTemplate 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskTemplateStorePortImpl implements CollabTaskTemplateStorePort {

    private final CollabTaskTemplateMapper mapper;

    @Override
    public CollabTaskTemplate create() {
        return new CollabTaskTemplatePO();
    }

    @Override
    public CollabTaskTemplate selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskTemplate> selectList(Wrapper<CollabTaskTemplate> queryWrapper) {
        return (List<CollabTaskTemplate>) (List<?>) mapper.selectList((Wrapper<CollabTaskTemplatePO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskTemplate entity) {
        return mapper.insert((CollabTaskTemplatePO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
