package org.flowengine.admin.infrastructure.library.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.admin.domain.model.library.entity.LibraryDocumentPO;
import org.flowengine.admin.domain.model.library.repository.LibraryDocumentRepository;
import org.flowengine.admin.infrastructure.library.mapper.LibraryDocumentMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 知识库文档仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class LibraryDocumentRepositoryAdapter implements LibraryDocumentRepository {

    private final LibraryDocumentMapper libraryDocumentMapper;

    @Override
    public Optional<LibraryDocumentPO> findById(Long id) {
        LibraryDocumentPO entity = libraryDocumentMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<LibraryDocumentPO> findByLibraryId(Long libraryId) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getLibraryId, libraryId);
        wrapper.orderByAsc(LibraryDocumentPO::getSort);
        return libraryDocumentMapper.selectList(wrapper);
    }

    @Override
    public List<LibraryDocumentPO> findByLibraryIdAndStatus(Long libraryId, String status) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getLibraryId, libraryId);
        wrapper.eq(LibraryDocumentPO::getStatus, status);
        wrapper.orderByAsc(LibraryDocumentPO::getSort)
               .orderByDesc(LibraryDocumentPO::getCreateTime);
        return libraryDocumentMapper.selectList(wrapper);
    }

    @Override
    public List<LibraryDocumentPO> findByParentId(Long parentId) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getParentId, parentId);
        wrapper.orderByAsc(LibraryDocumentPO::getSort);
        return libraryDocumentMapper.selectList(wrapper);
    }

    @Override
    public List<LibraryDocumentPO> findTopLevelByLibraryId(Long libraryId) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getLibraryId, libraryId);
        wrapper.isNull(LibraryDocumentPO::getParentId);
        wrapper.orderByAsc(LibraryDocumentPO::getSort);
        return libraryDocumentMapper.selectList(wrapper);
    }

    @Override
    public Long save(LibraryDocumentPO entity) {
        libraryDocumentMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(LibraryDocumentPO entity) {
        return libraryDocumentMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return libraryDocumentMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByLibraryId(Long libraryId) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getLibraryId, libraryId);
        return libraryDocumentMapper.delete(wrapper) > 0;
    }

    @Override
    public Long countByLibraryId(Long libraryId) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getLibraryId, libraryId);
        return libraryDocumentMapper.selectCount(wrapper);
    }

    @Override
    public boolean incrementViewCount(Long id) {
        LibraryDocumentPO entity = libraryDocumentMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setViewCount(entity.getViewCount() == null ? 1 : entity.getViewCount() + 1);
        return libraryDocumentMapper.updateById(entity) > 0;
    }

    @Override
    public boolean incrementLikeCount(Long id) {
        LibraryDocumentPO entity = libraryDocumentMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setLikeCount(entity.getLikeCount() == null ? 1 : entity.getLikeCount() + 1);
        return libraryDocumentMapper.updateById(entity) > 0;
    }

    @Override
    public boolean decrementLikeCount(Long id) {
        LibraryDocumentPO entity = libraryDocumentMapper.selectById(id);
        if (entity == null || entity.getLikeCount() == null || entity.getLikeCount() <= 0) {
            return false;
        }
        entity.setLikeCount(entity.getLikeCount() - 1);
        return libraryDocumentMapper.updateById(entity) > 0;
    }

    @Override
    public IPage<LibraryDocumentPO> queryPage(Page<LibraryDocumentPO> page, Long libraryId, Long parentId,
                                              String documentType, String status, String isTop, String isRecommend,
                                              String title, LocalDateTime startTime, LocalDateTime endTime) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(libraryId != null, LibraryDocumentPO::getLibraryId, libraryId)
               .eq(parentId != null, LibraryDocumentPO::getParentId, parentId)
               .eq(StringUtils.isNotBlank(documentType), LibraryDocumentPO::getDocumentType, documentType)
               .eq(StringUtils.isNotBlank(status), LibraryDocumentPO::getStatus, status)
               .eq(StringUtils.isNotBlank(isTop), LibraryDocumentPO::getIsTop, isTop)
               .eq(StringUtils.isNotBlank(isRecommend), LibraryDocumentPO::getIsRecommend, isRecommend)
               .like(StringUtils.isNotBlank(title), LibraryDocumentPO::getTitle, title)
               .ge(startTime != null, LibraryDocumentPO::getCreateTime, startTime)
               .le(endTime != null, LibraryDocumentPO::getCreateTime, endTime)
               .orderByDesc(LibraryDocumentPO::getIsTop)
               .orderByAsc(LibraryDocumentPO::getSort)
               .orderByDesc(LibraryDocumentPO::getCreateTime);
        return libraryDocumentMapper.selectPage(page, wrapper);
    }

    @Override
    public List<LibraryDocumentPO> findByLibraryIdAndIsTop(Long libraryId, String isTop, String status) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getLibraryId, libraryId)
               .eq(LibraryDocumentPO::getIsTop, isTop)
               .eq(LibraryDocumentPO::getStatus, status)
               .orderByAsc(LibraryDocumentPO::getSort);
        return libraryDocumentMapper.selectList(wrapper);
    }

    @Override
    public List<LibraryDocumentPO> findByLibraryIdAndIsRecommend(Long libraryId, String isRecommend, String status) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getLibraryId, libraryId)
               .eq(LibraryDocumentPO::getIsRecommend, isRecommend)
               .eq(LibraryDocumentPO::getStatus, status)
               .orderByDesc(LibraryDocumentPO::getViewCount);
        return libraryDocumentMapper.selectList(wrapper);
    }
}
