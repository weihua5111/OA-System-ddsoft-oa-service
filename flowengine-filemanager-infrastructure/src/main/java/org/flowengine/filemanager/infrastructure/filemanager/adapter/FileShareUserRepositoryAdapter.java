package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShareUser;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareUserRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerShareUserMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerShareUserPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 文件分享用户仓储适配器实现
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class FileShareUserRepositoryAdapter implements FileShareUserRepository {

    private final FeFileManagerShareUserMapper shareUserMapper;

    @Override
    public int markRead(Long shareId, String userId) {
        return shareUserMapper.markRead(shareId, userId);
    }

    @Override
    public List<FileShareUser> findByShareId(Long shareId) {
        List<FeFileManagerShareUserPO> pos = shareUserMapper.selectByShareId(shareId);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<FileShareUser> findByUserAndShare(Long shareId, String userId) {
        FeFileManagerShareUserPO po = shareUserMapper.selectByUserAndShare(shareId, userId);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public int insertBatch(List<FileShareUser> shareUsers) {
        List<FeFileManagerShareUserPO> pos = shareUsers.stream().map(this::convertToPO).collect(Collectors.toList());
        return shareUserMapper.insertBatch(pos);
    }

    @Override
    public int insert(FileShareUser shareUser) {
        FeFileManagerShareUserPO po = convertToPO(shareUser);
        return shareUserMapper.insert(po);
    }

    @Override
    public int deleteByShareId(Long shareId) {
        return shareUserMapper.deleteByShareId(shareId);
    }

    @Override
    public int deleteByExpiredShares() {
        return shareUserMapper.deleteByExpiredShares();
    }

    @Override
    public int deleteByFileNotExistsShares() {
        return shareUserMapper.deleteByFileNotExistsShares();
    }

    /**
     * PO 转 领域模型
     */
    private FileShareUser convertToDomain(FeFileManagerShareUserPO po) {
        if (po == null) {
            return null;
        }
        return FileShareUser.builder()
                .id(po.getId())
                .shareId(po.getShareId())
                .userId(po.getUserId())
                .userName(po.getUserName())
                .readFlag(po.getReadFlag())
                .tenantCode(po.getTenantCode())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }

    /**
     * 领域模型 转 PO
     */
    private FeFileManagerShareUserPO convertToPO(FileShareUser shareUser) {
        if (shareUser == null) {
            return null;
        }
        FeFileManagerShareUserPO po = new FeFileManagerShareUserPO();
        po.setId(shareUser.getId());
        po.setShareId(shareUser.getShareId());
        po.setUserId(shareUser.getUserId());
        po.setUserName(shareUser.getUserName());
        po.setReadFlag(shareUser.getReadFlag());
        po.setTenantCode(shareUser.getTenantCode());
        po.setCreateBy(shareUser.getCreateBy());
        po.setCreateTime(shareUser.getCreateTime());
        po.setUpdateBy(shareUser.getUpdateBy());
        po.setUpdateTime(shareUser.getUpdateTime());
        po.setDelFlag(shareUser.getDelFlag());
        return po;
    }
}
