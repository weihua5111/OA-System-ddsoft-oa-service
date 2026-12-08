package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskNotify;
import org.flowengine.oaproject.task.domain.repository.CollabTaskNotifyStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskNotifyPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskNotifyMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskNotify 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskNotifyStorePortImpl implements CollabTaskNotifyStorePort {

    private final CollabTaskNotifyMapper mapper;

    @Override
    public CollabTaskNotify create() {
        return new CollabTaskNotifyPO();
    }

    @Override
    public CollabTaskNotify selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskNotify> selectList(Wrapper<CollabTaskNotify> queryWrapper) {
        return (List<CollabTaskNotify>) (List<?>) mapper.selectList((Wrapper<CollabTaskNotifyPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends IPage<CollabTaskNotify>> E selectPage(E page, Wrapper<CollabTaskNotify> queryWrapper) {
        return (E) (Object) mapper.selectPage((IPage<CollabTaskNotifyPO>) (IPage<?>) page, (Wrapper<CollabTaskNotifyPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskNotify entity) {
        return mapper.insert((CollabTaskNotifyPO) entity);
    }

    @Override
    public int updateById(CollabTaskNotify entity) {
        return mapper.updateById((CollabTaskNotifyPO) entity);
    }
}
