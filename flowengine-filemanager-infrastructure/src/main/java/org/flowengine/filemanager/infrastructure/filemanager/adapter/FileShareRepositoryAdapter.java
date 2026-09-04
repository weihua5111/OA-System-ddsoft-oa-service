package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerShareMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerShareUserMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerSharePO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 20260904-文件分享仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FileShareRepositoryAdapter implements FileShareRepository {

    private final FeFileManagerShareMapper shareMapper;
    private final FeFileManagerShareUserMapper shareUserMapper;

    @Override
    public Optional<FileShare> findById(Long id) {
        return Optional.empty();
    }

    @Override
    public Optional<FileShare> findByShareCode(String shareCode) {
        FeFileManagerSharePO po = shareMapper.selectByShareCode(shareCode);
        return Optional.ofNullable(po).map(this::toEntity);
    }

    @Override
    public FileShare save(FileShare fileShare) {
        FeFileManagerSharePO po = toPO(fileShare);
        if (fileShare.getId() == null) {
            shareMapper.insert(po);
            fileShare.setId(po.getId());
        } else {
            shareMapper.updateById(po);
        }
        return fileShare;
    }

    @Override
    public boolean deleteById(Long id) {
        return false;
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        return 0;
    }

    @Override
    public List<FileShare> findByFileId(Long fileId) {
        return List.of();
    }

    @Override
    public List<FileShare> findValidByFileId(Long fileId) {
        return List.of();
    }

    @Override
    public List<FileShare> findByCreateBy(String createBy) {
        return List.of();
    }

    @Override
    public List<FileShare> findRecentByCreateBy(String createBy, int limit) {
        return List.of();
    }

    @Override
    public List<FileShare> findByShareType(String shareType) {
        return List.of();
    }

    @Override
    public List<FileShare> findByShareRange(String shareRange) {
        return List.of();
    }

    @Override
    public List<FileShare> findAllValid() {
        return List.of();
    }

    @Override
    public List<FileShare> findExpired() {
        return List.of();
    }

    @Override
    public List<FileShare> findExpiringSoon(int days) {
        return List.of();
    }

    @Override
    public long countByFileId(Long fileId) {
        return 0;
    }

    @Override
    public long countValidByFileId(Long fileId) {
        return 0;
    }

    @Override
    public long countByCreateBy(String createBy) {
        return 0;
    }

    @Override
    public long countAll() {
        return 0;
    }

    @Override
    public boolean incrementViewCount(Long id) {
        return false;
    }

    @Override
    public boolean updatePermissions(Long id, String btnDown, String btnEdit, String btnSaveas) {
        return false;
    }

    @Override
    public boolean updateExpireTime(Long id, LocalDateTime expireTime) {
        return false;
    }

    @Override
    public boolean updatePassword(Long id, String password) {
        return false;
    }

    @Override
    public boolean removePassword(Long id) {
        return false;
    }

    @Override
    public int cleanExpired() {
        return shareMapper.deleteExpired();
    }

    @Override
    public int cleanByFileId(Long fileId) {
        return 0;
    }

    @Override
    public boolean existsByShareCode(String shareCode) {
        return shareMapper.selectByShareCode(shareCode) != null;
    }

    @Override
    public String generateUniqueShareCode() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private FileShare toEntity(FeFileManagerSharePO po) {
        if (po == null) return null;
        return FileShare.builder()
                .id(po.getId())
                .shareCode(po.getShareCode())
                .fileId(po.getFileId())
                .fileIds(po.getFileIds())
                .shareType(po.getShareType())
                .shareRange(po.getShareRange())
                .password(po.getPassword())
                .effectiveTime(po.getEffectiveTime())
                .expireTime(po.getExpireTime())
                .btnDown(po.getBtnDown())
                .btnEdit(po.getBtnEdit())
                .btnSaveas(po.getBtnSaveas())
                .viewCount(po.getViewCount())
                .delFlag(po.getDelFlag())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .tenantCode(po.getTenantCode())
                .build();
    }

    private FeFileManagerSharePO toPO(FileShare entity) {
        if (entity == null) return null;
        FeFileManagerSharePO po = new FeFileManagerSharePO();
        po.setId(entity.getId());
        po.setShareCode(entity.getShareCode());
        po.setFileId(entity.getFileId());
        po.setFileIds(entity.getFileIds());
        po.setShareType(entity.getShareType());
        po.setShareRange(entity.getShareRange());
        po.setPassword(entity.getPassword());
        po.setEffectiveTime(entity.getEffectiveTime());
        po.setExpireTime(entity.getExpireTime());
        po.setBtnDown(entity.getBtnDown());
        po.setBtnEdit(entity.getBtnEdit());
        po.setBtnSaveas(entity.getBtnSaveas());
        po.setViewCount(entity.getViewCount());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setTenantCode(entity.getTenantCode());
        return po;
    }
}