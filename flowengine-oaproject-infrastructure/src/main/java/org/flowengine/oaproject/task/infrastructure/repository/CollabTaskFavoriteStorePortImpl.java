package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskFavorite;
import org.flowengine.oaproject.task.domain.repository.CollabTaskFavoriteStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFavoritePO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFavoriteMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskFavorite 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskFavoriteStorePortImpl implements CollabTaskFavoriteStorePort {

    private final CollabTaskFavoriteMapper mapper;

    @Override
    public CollabTaskFavorite create() {
        return new CollabTaskFavoritePO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskFavorite> selectList(Wrapper<CollabTaskFavorite> queryWrapper) {
        return (List<CollabTaskFavorite>) (List<?>) mapper.selectList((Wrapper<CollabTaskFavoritePO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public long selectCount(Wrapper<CollabTaskFavorite> queryWrapper) {
        return mapper.selectCount((Wrapper<CollabTaskFavoritePO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskFavorite entity) {
        return mapper.insert((CollabTaskFavoritePO) entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int delete(Wrapper<CollabTaskFavorite> queryWrapper) {
        return mapper.delete((Wrapper<CollabTaskFavoritePO>) (Wrapper<?>) queryWrapper);
    }
}
