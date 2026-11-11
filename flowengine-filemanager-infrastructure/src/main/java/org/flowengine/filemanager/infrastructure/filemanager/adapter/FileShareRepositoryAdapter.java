package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerShareMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerSharePO;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * 文件分享仓储适配器实现
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FileShareRepositoryAdapter implements FileShareRepository {

    private final FeFileManagerShareMapper shareMapper;

    @Override
    public Optional<FileShare> findByShareCode(String shareCode) {
        FeFileManagerSharePO po = shareMapper.selectByShareCode(shareCode);
        return Optional.ofNullable(po).map(this::toEntity);
    }

    @Override
    public Optional<FileShare> findById(Long id) {
        FeFileManagerSharePO po = shareMapper.selectById(id);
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
    public FileShare update(FileShare fileShare) {
        FeFileManagerSharePO po = toPO(fileShare);
        shareMapper.updateById(po);
        return fileShare;
    }

    @Override
    public int deleteById(Long id) {
        return shareMapper.deleteById(id);
    }

    @Override
    public int deleteByFileId(Long fileId) {
        return shareMapper.deleteByFileId(fileId);
    }

    @Override
    public java.util.List<FileShare> findByUserId(String userId) {
        java.util.List<FeFileManagerSharePO> pos = shareMapper.selectByUserId(userId);
        return pos.stream().map(this::toEntity).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public java.util.List<FileShare> findByFileId(Long fileId) {
        java.util.List<FeFileManagerSharePO> pos = shareMapper.selectByFileId(fileId);
        return pos.stream().map(this::toEntity).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public java.util.List<FileShare> findSharesContainingFile(Long fileId) {
        java.util.List<FeFileManagerSharePO> pos = shareMapper.selectSharesContainingFile(fileId);
        return pos.stream().map(this::toEntity).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public int cleanExpired() {
        return shareMapper.deleteExpired();
    }

    @Override
    public boolean existsByShareCode(String shareCode) {
        return shareMapper.selectByShareCode(shareCode) != null;
    }

    @Override
    public String generateUniqueShareCode() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    // ==================== EmbedPreviewService 需要的扩展方法实现 ====================

    @Override
    public int updatePermissions(Long id, String readAuth, String downloadAuth, String editAuth) {
        return shareMapper.updatePermissions(id, readAuth, downloadAuth, editAuth);
    }

    @Override
    public java.util.List<FileShare> findRecentByCreateBy(String createBy, int limit) {
        java.util.List<FeFileManagerSharePO> pos = shareMapper.findRecentByCreateBy(createBy, limit);
        return pos.stream().map(this::toEntity).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public java.util.List<FileShare> findValidByFileId(Long fileId) {
        java.util.List<FeFileManagerSharePO> pos = shareMapper.findValidByFileId(fileId);
        return pos.stream().map(this::toEntity).collect(java.util.stream.Collectors.toList());
    }

    /**
     * 20260910-chenweihua-按分享码查询分享文件列表
     */
    @Override
    public java.util.List<java.util.Map<String, Object>> selectShareFiles(String shareCode) {
        return shareMapper.selectShareFiles(shareCode);
    }

    /**
     * 20261111-chenweihua-免登录分享：分享根节点列表
     */
    @Override
    public java.util.List<java.util.Map<String, Object>> selectAnonShareFiles(String shareCode) {
        return shareMapper.selectAnonShareFiles(shareCode);
    }

    /**
     * 20261111-chenweihua-免登录分享：目录下一层子项
     */
    @Override
    public java.util.List<java.util.Map<String, Object>> selectAnonShareChildren(Long parentId) {
        return shareMapper.selectAnonShareChildren(parentId);
    }

    /**
     * 20260910-chenweihua-查询我发起的分享（分页）
     */
    @Override
    public java.util.List<java.util.Map<String, Object>> selectMyShareList(String createBy, int offset, int limit) {
        return shareMapper.selectMyShareList(createBy, offset, limit);
    }

    /**
     * 20260910-chenweihua-查询发给我的分享（分页）
     */
    @Override
    public java.util.List<java.util.Map<String, Object>> selectToMeShareList(String userId, int offset, int limit) {
        return shareMapper.selectToMeShareList(userId, offset, limit);
    }

    /**
     * 20261005-chenweihua-统计发给我的未读分享数（不分页）
     */
    @Override
    public long countUnReadToMeShare(String userId) {
        Long count = shareMapper.countUnReadToMeShare(userId);
        return count == null ? 0L : count;
    }

    /**
     * 20261026-chenweihua-统计我发起的分享数（侧栏计数）
     */
    @Override
    public long countMyShare(String createBy) {
        Long count = shareMapper.countMyShare(createBy);
        return count == null ? 0L : count;
    }

    /**
     * 20261026-chenweihua-统计发给我的分享数（侧栏计数）
     */
    @Override
    public long countToMeShare(String userId) {
        Long count = shareMapper.countToMeShare(userId);
        return count == null ? 0L : count;
    }

    /**
     * 20260910-chenweihua-增加分享浏览次数
     */
    @Override
    public int incrementViewCount(String shareCode) {
        return shareMapper.incrementViewCount(shareCode);
    }

    /**
     * 20260910-chenweihua-按分享码删除分享
     */
    @Override
    public int deleteByShareCode(String shareCode) {
        return shareMapper.deleteByShareCode(shareCode);
    }

    /**
     * 20260910-chenweihua-删除文件已不存在的分享
     */
    @Override
    public int deleteByFileNotExists() {
        return shareMapper.deleteByFileNotExists();
    }

    /**
     * 20260910-chenweihua-统计过期分享数量
     */
    @Override
    public int countExpired() {
        return shareMapper.countExpired();
    }

    /**
     * 20260910-chenweihua-统计文件已删除的分享数量
     */
    @Override
    public int countByFileNotExists() {
        return shareMapper.countByFileNotExists();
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