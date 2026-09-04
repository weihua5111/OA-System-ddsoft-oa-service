package org.flowengine.admin.infrastructure.library.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.library.entity.LibraryDocumentPO;
import org.flowengine.admin.domain.model.library.repository.LibraryDocumentRepository;
import org.flowengine.admin.infrastructure.library.mapper.LibraryDocumentMapper;
import org.springframework.stereotype.Component;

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
}
