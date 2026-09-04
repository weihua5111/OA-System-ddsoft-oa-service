package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.community.dto.CollectedWorksQueryDTO;
import org.flowengine.admin.application.community.vo.CollectedWorksVO;
import org.flowengine.admin.domain.model.community.entity.CollectedWorksEntity;
import org.flowengine.admin.domain.model.community.repository.CollectedWorksRepository;
import org.flowengine.admin.infrastructure.community.mapper.CollectedWorksMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 作品集仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class CollectedWorksRepositoryAdapter implements CollectedWorksRepository {

    private final CollectedWorksMapper collectedWorksMapper;

    @Override
    public Optional<CollectedWorksEntity> findById(Long id) {
        CollectedWorksEntity entity = collectedWorksMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public CollectedWorksEntity save(CollectedWorksEntity entity) {
        collectedWorksMapper.insert(entity);
        return entity;
    }

    @Override
    public boolean updateById(CollectedWorksEntity entity) {
        return collectedWorksMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return collectedWorksMapper.deleteById(id) > 0;
    }

    @Override
    public IPage<CollectedWorksVO> findCollectedWorksPage(Integer pageNo, Integer pageSize, CollectedWorksQueryDTO dto) {
        Page<CollectedWorksVO> page = new Page<>(pageNo, pageSize);
        return collectedWorksMapper.selectCollectedWorksPage(page, dto);
    }

    @Override
    public IPage<CollectedWorksVO> findMyCollectedWorksPage(Integer pageNo, Integer pageSize, Long userId, CollectedWorksQueryDTO dto) {
        Page<CollectedWorksVO> page = new Page<>(pageNo, pageSize);
        return collectedWorksMapper.selectMyCollectedWorksPage(page, userId, dto);
    }
}
