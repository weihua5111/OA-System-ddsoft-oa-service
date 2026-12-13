package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.Collection;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmDocumentMapper;
import org.flowengine.pm.domain.model.entity.PmDocument;
import org.flowengine.infrastructure.pm.persistence.PmDocumentPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmDocumentConverter;
import org.flowengine.pm.domain.repository.PmDocumentRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_document 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmDocumentRepositoryImpl implements PmDocumentRepository {

    private final PmDocumentMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmDocument selectById(Long id) {
        LambdaQueryWrapper<PmDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocumentPO::getId, id);
        wrapper.eq(PmDocumentPO::getDelFlag, NOT_DELETED);
        return PmDocumentConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmDocument> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDocumentPO::getId, ids);
        wrapper.eq(PmDocumentPO::getDelFlag, NOT_DELETED);
        return PmDocumentConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countByDirIds(Collection<Long> dirIds) {
        if (dirIds == null || dirIds.isEmpty()) {
            return 0L;
        }
        LambdaQueryWrapper<PmDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDocumentPO::getDirId, dirIds);
        wrapper.eq(PmDocumentPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public PageResult<PmDocument> selectPageByProject(int pageNum, int pageSize, Long projectId, Long dirId) {
        LambdaQueryWrapper<PmDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocumentPO::getProjectId, projectId);
        wrapper.eq(dirId != null, PmDocumentPO::getDirId, dirId);
        wrapper.orderByDesc(PmDocumentPO::getCreateTime);
        wrapper.eq(PmDocumentPO::getDelFlag, NOT_DELETED);
        Page<PmDocumentPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmDocumentConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<PmDocument> searchTopByNameLike(Collection<Long> projectIds, String keyword, int limit) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmDocumentPO::getId, PmDocumentPO::getProjectId, PmDocumentPO::getName,
                PmDocumentPO::getFileName, PmDocumentPO::getDocType, PmDocumentPO::getUpdateTime);
        wrapper.in(PmDocumentPO::getProjectId, projectIds);
        wrapper.like(PmDocumentPO::getName, keyword);
        wrapper.orderByDesc(PmDocumentPO::getUpdateTime);
        wrapper.eq(PmDocumentPO::getDelFlag, NOT_DELETED);
        // 与原口径一致：Page(1, limit, false) 不查 count
        Page<PmDocumentPO> page = mapper.selectPage(new Page<>(1, limit, false), wrapper);
        return PmDocumentConverter.toDomainList(page.getRecords());
    }

    @Override
    public long countByProjectIdsAndNameLike(Collection<Long> projectIds, String keyword) {
        if (projectIds == null || projectIds.isEmpty()) {
            return 0L;
        }
        LambdaQueryWrapper<PmDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDocumentPO::getProjectId, projectIds).like(PmDocumentPO::getName, keyword);
        wrapper.eq(PmDocumentPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmDocument entity) {
        PmDocumentPO po = PmDocumentConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmDocument patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmDocumentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmDocumentPO::getId, patch.getId());
        wrapper.eq(PmDocumentPO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmDocumentPO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmDocumentPO::getProjectId, patch.getProjectId())
               .set(patch.getDirId() != null, PmDocumentPO::getDirId, patch.getDirId())
               .set(patch.getName() != null, PmDocumentPO::getName, patch.getName())
               .set(patch.getCurrentVersion() != null, PmDocumentPO::getCurrentVersion, patch.getCurrentVersion())
               .set(patch.getOssId() != null, PmDocumentPO::getOssId, patch.getOssId())
               .set(patch.getFileName() != null, PmDocumentPO::getFileName, patch.getFileName())
               .set(patch.getFileSize() != null, PmDocumentPO::getFileSize, patch.getFileSize())
               .set(patch.getDocType() != null, PmDocumentPO::getDocType, patch.getDocType())
               .set(patch.getTaskId() != null, PmDocumentPO::getTaskId, patch.getTaskId())
               .set(patch.getMilestoneId() != null, PmDocumentPO::getMilestoneId, patch.getMilestoneId())
               .set(patch.getAcceptanceStatus() != null, PmDocumentPO::getAcceptanceStatus, patch.getAcceptanceStatus())
               .set(patch.getAcceptorId() != null, PmDocumentPO::getAcceptorId, patch.getAcceptorId())
               .set(patch.getUploaderId() != null, PmDocumentPO::getUploaderId, patch.getUploaderId())
               .set(patch.getUploaderName() != null, PmDocumentPO::getUploaderName, patch.getUploaderName())
               .set(PmDocumentPO::getUpdateBy, patch.getUpdateBy())
               .set(PmDocumentPO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmDocumentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmDocumentPO::getId, ids)
               .eq(PmDocumentPO::getDelFlag, NOT_DELETED)
               .set(PmDocumentPO::getDelFlag, DELETED)
               .set(PmDocumentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmDocument> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocumentPO::getProjectId, projectId);
        wrapper.eq(PmDocumentPO::getDelFlag, NOT_DELETED);
        return PmDocumentConverter.toDomainList(mapper.selectList(wrapper));
    }
}
