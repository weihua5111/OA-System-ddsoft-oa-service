package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTask 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskStorePortImpl implements CollabTaskStorePort {

    private final CollabTaskMapper mapper;

    @Override
    public CollabTask create() {
        return new CollabTaskPO();
    }

    @Override
    public CollabTask selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTask> selectBatchIds(Collection<? extends Serializable> idList) {
        return (List<CollabTask>) (List<?>) mapper.selectBatchIds(idList);
    }

    @Override
    @SuppressWarnings("unchecked")
    public CollabTask selectOne(Wrapper<CollabTask> queryWrapper) {
        return mapper.selectOne((Wrapper<CollabTaskPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTask> selectList(Wrapper<CollabTask> queryWrapper) {
        return (List<CollabTask>) (List<?>) mapper.selectList((Wrapper<CollabTaskPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends IPage<CollabTask>> E selectPage(E page, Wrapper<CollabTask> queryWrapper) {
        return (E) (Object) mapper.selectPage((IPage<CollabTaskPO>) (IPage<?>) page, (Wrapper<CollabTaskPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTask entity) {
        return mapper.insert((CollabTaskPO) entity);
    }

    @Override
    public int updateById(CollabTask entity) {
        return mapper.updateById((CollabTaskPO) entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int update(CollabTask entity, Wrapper<CollabTask> updateWrapper) {
        return mapper.update((CollabTaskPO) entity, (Wrapper<CollabTaskPO>) (Wrapper<?>) updateWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTask> selectRecyclePage(String keyword, Long deptId, int offset, int size) {
        return (List<CollabTask>) (List<?>) mapper.selectRecyclePage(keyword, deptId, offset, size);
    }

    @Override
    public long countRecycle(String keyword, Long deptId) {
        return mapper.countRecycle(keyword, deptId);
    }

    @Override
    public int restoreById(Long id) {
        return mapper.restoreById(id);
    }

    @Override
    public List<Long> selectSubtreeIds(Long id, String tenantId) {
        return mapper.selectSubtreeIds(id, tenantId);
    }

    @Override
    public int softDeleteSubtree(Long id, Long userId, String tenantId) {
        return mapper.softDeleteSubtree(id, userId, tenantId);
    }

    @Override
    public int restoreSubtree(Long id, String tenantId) {
        return mapper.restoreSubtree(id, tenantId);
    }

    @Override
    public int deleteForeverById(Long id) {
        return mapper.deleteForeverById(id);
    }

    @Override
    public int deleteForeverSubtree(Long id, String tenantId) {
        return mapper.deleteForeverSubtree(id, tenantId);
    }
}
