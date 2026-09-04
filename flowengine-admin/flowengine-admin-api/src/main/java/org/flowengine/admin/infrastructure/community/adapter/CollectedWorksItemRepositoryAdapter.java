package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.community.vo.CollectedWorksItemVO;
import org.flowengine.admin.domain.model.community.entity.CollectedWorksItemEntity;
import org.flowengine.admin.domain.model.community.repository.CollectedWorksItemRepository;
import org.flowengine.admin.infrastructure.community.mapper.CollectedWorksItemMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 作品集作品仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class CollectedWorksItemRepositoryAdapter implements CollectedWorksItemRepository {

    private final CollectedWorksItemMapper collectedWorksItemMapper;

    @Override
    public Optional<CollectedWorksItemEntity> findById(Long id) {
        CollectedWorksItemEntity entity = collectedWorksItemMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<CollectedWorksItemEntity> findByWorksId(Long worksId) {
        LambdaQueryWrapper<CollectedWorksItemEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksItemEntity::getWorksId, worksId);
        wrapper.orderByAsc(CollectedWorksItemEntity::getSortOrder);
        return collectedWorksItemMapper.selectList(wrapper);
    }

    @Override
    public Long save(CollectedWorksItemEntity entity) {
        collectedWorksItemMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(CollectedWorksItemEntity entity) {
        return collectedWorksItemMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return collectedWorksItemMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByWorksId(Long worksId) {
        LambdaQueryWrapper<CollectedWorksItemEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksItemEntity::getWorksId, worksId);
        return collectedWorksItemMapper.delete(wrapper) > 0;
    }

    @Override
    public boolean saveBatch(List<CollectedWorksItemEntity> entities) {
        for (CollectedWorksItemEntity entity : entities) {
            collectedWorksItemMapper.insert(entity);
        }
        return true;
    }

    @Override
    public IPage<CollectedWorksItemVO> findItemPage(Integer pageNo, Integer pageSize, Long worksId) {
        Page<CollectedWorksItemVO> page = new Page<>(pageNo, pageSize);
        return collectedWorksItemMapper.selectItemPage(page, worksId);
    }
}
