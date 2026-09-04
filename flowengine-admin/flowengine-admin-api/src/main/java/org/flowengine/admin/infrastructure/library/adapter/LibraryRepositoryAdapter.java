package org.flowengine.admin.infrastructure.library.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.admin.domain.model.library.entity.LibraryPO;
import org.flowengine.admin.domain.model.library.repository.LibraryRepository;
import org.flowengine.admin.infrastructure.library.mapper.LibraryMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 知识库仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class LibraryRepositoryAdapter implements LibraryRepository {

    private final LibraryMapper libraryMapper;

    @Override
    public Optional<LibraryPO> findById(Long id) {
        LibraryPO entity = libraryMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public Optional<LibraryPO> findByLibraryCode(String libraryCode) {
        LambdaQueryWrapper<LibraryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryPO::getLibraryCode, libraryCode);
        LibraryPO entity = libraryMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<LibraryPO> findAll() {
        LambdaQueryWrapper<LibraryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(LibraryPO::getCreateTime);
        return libraryMapper.selectList(wrapper);
    }

    @Override
    public List<LibraryPO> findAllPublished() {
        LambdaQueryWrapper<LibraryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryPO::getStatus, LibraryPO.STATUS_PUBLISHED);
        wrapper.orderByDesc(LibraryPO::getCreateTime);
        return libraryMapper.selectList(wrapper);
    }

    @Override
    public List<LibraryPO> findByCategory(String category) {
        LambdaQueryWrapper<LibraryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryPO::getCategory, category);
        wrapper.orderByDesc(LibraryPO::getCreateTime);
        return libraryMapper.selectList(wrapper);
    }

    @Override
    public Long save(LibraryPO entity) {
        libraryMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(LibraryPO entity) {
        return libraryMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return libraryMapper.deleteById(id) > 0;
    }

    @Override
    public boolean incrementViewCount(Long id) {
        LibraryPO entity = libraryMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setViewCount(entity.getViewCount() == null ? 1 : entity.getViewCount() + 1);
        return libraryMapper.updateById(entity) > 0;
    }

    @Override
    public boolean incrementLikeCount(Long id) {
        LibraryPO entity = libraryMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setLikeCount(entity.getLikeCount() == null ? 1 : entity.getLikeCount() + 1);
        return libraryMapper.updateById(entity) > 0;
    }

    @Override
    public boolean decrementLikeCount(Long id) {
        LibraryPO entity = libraryMapper.selectById(id);
        if (entity == null || entity.getLikeCount() == null || entity.getLikeCount() <= 0) {
            return false;
        }
        entity.setLikeCount(entity.getLikeCount() - 1);
        return libraryMapper.updateById(entity) > 0;
    }

    @Override
    public boolean incrementCollectCount(Long id) {
        LibraryPO entity = libraryMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setCollectCount(entity.getCollectCount() == null ? 1 : entity.getCollectCount() + 1);
        return libraryMapper.updateById(entity) > 0;
    }

    @Override
    public boolean decrementCollectCount(Long id) {
        LibraryPO entity = libraryMapper.selectById(id);
        if (entity == null || entity.getCollectCount() == null || entity.getCollectCount() <= 0) {
            return false;
        }
        entity.setCollectCount(entity.getCollectCount() - 1);
        return libraryMapper.updateById(entity) > 0;
    }

    @Override
    public boolean updateDocumentCount(Long id, Integer count) {
        LibraryPO entity = libraryMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setDocumentCount(count);
        return libraryMapper.updateById(entity) > 0;
    }

    @Override
    public IPage<LibraryPO> queryPage(Page<LibraryPO> page, String libraryCode, String libraryName,
                                       String category, String status, String accessLevel,
                                       LocalDateTime startTime, LocalDateTime endTime) {
        LambdaQueryWrapper<LibraryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StringUtils.isNotBlank(libraryCode), LibraryPO::getLibraryCode, libraryCode)
               .like(StringUtils.isNotBlank(libraryName), LibraryPO::getLibraryName, libraryName)
               .eq(StringUtils.isNotBlank(category), LibraryPO::getCategory, category)
               .eq(StringUtils.isNotBlank(status), LibraryPO::getStatus, status)
               .eq(StringUtils.isNotBlank(accessLevel), LibraryPO::getAccessLevel, accessLevel)
               .ge(startTime != null, LibraryPO::getCreateTime, startTime)
               .le(endTime != null, LibraryPO::getCreateTime, endTime)
               .orderByDesc(LibraryPO::getCreateTime);
        return libraryMapper.selectPage(page, wrapper);
    }

    @Override
    public boolean checkCodeUnique(String libraryCode, Long excludeId) {
        LambdaQueryWrapper<LibraryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryPO::getLibraryCode, libraryCode)
               .ne(excludeId != null, LibraryPO::getId, excludeId);
        return libraryMapper.selectCount(wrapper) == 0;
    }
}
