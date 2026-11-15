package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerAuthMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerAuthPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 文件权限仓储适配器实现
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class FileAuthRepositoryAdapter implements FileAuthRepository {

    private final FeFileManagerAuthMapper fileManagerAuthMapper;

    @Override
    public Optional<FileAuth> findAuthByFileId(Long fileId) {
        List<FeFileManagerAuthPO> pos = fileManagerAuthMapper.selectByFileId(fileId);
        return pos.stream().findFirst().map(this::convertToDomain);
    }

    @Override
    public List<FileAuth> findByFileId(Long fileId) {
        List<FeFileManagerAuthPO> pos = fileManagerAuthMapper.selectByFileId(fileId);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<FileAuth> findUserAuth(Long fileId, String userId, String authType) {
        FeFileManagerAuthPO po = fileManagerAuthMapper.selectUserAuth(fileId, userId, authType);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public java.util.List<FileAuth> findUserAuthsByFileIds(java.util.List<Long> fileIds, String userId, String authType) {
        if (fileIds == null || fileIds.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return fileManagerAuthMapper.selectUserAuthsByFileIds(fileIds, userId, authType).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public int deleteByFileId(Long fileId) {
        return fileManagerAuthMapper.deleteByFileId(fileId);
    }

    @Override
    public int insertBatch(List<FileAuth> auths) {
        if (auths == null || auths.isEmpty()) {
            return 0;
        }
        List<FeFileManagerAuthPO> pos = auths.stream().map(this::convertToPO).collect(Collectors.toList());
        return fileManagerAuthMapper.insertBatch(pos);
    }

    @Override
    public FileAuth updateById(FileAuth auth) {
        FeFileManagerAuthPO po = convertToPO(auth);
        fileManagerAuthMapper.updateById(po);
        return convertToDomain(po);
    }

    @Override
    public FileAuth save(FileAuth auth) {
        FeFileManagerAuthPO po = convertToPO(auth);
        fileManagerAuthMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public void deleteById(Long id) {
        fileManagerAuthMapper.deleteById(id);
    }

    @Override
    public int deleteInheritedByFileId(Long fileId) {
        return fileManagerAuthMapper.deleteInheritedByFileId(fileId);
    }

    /**
     * 将领域模型转换为持久化模型
     * @param auth 领域模型
     * @return 持久化模型
     */
    private FeFileManagerAuthPO convertToPO(FileAuth auth) {
        if (auth == null) {
            return null;
        }
        
        FeFileManagerAuthPO po = new FeFileManagerAuthPO();
        po.setId(auth.getId());
        po.setFileId(auth.getFileId());
        po.setAuthType(auth.getAuthType());
        po.setAuthObjId(auth.getAuthObjId());
        po.setAuthObjName(auth.getAuthObjName());
        po.setAuthObjType(auth.getAuthObjType());
        po.setReadAuth(auth.getReadAuth());
        po.setDownAuth(auth.getDownAuth());
        po.setEditAuth(auth.getEditAuth());
        po.setDelAuth(auth.getDelAuth());
        po.setCreateAuth(auth.getCreateAuth());
        po.setOwnerAuth(auth.getOwnerAuth());
        po.setLoggerAuth(auth.getLoggerAuth());
        po.setInheritFlag(auth.getInheritFlag());
        po.setTenantCode(auth.getTenantCode());
        po.setCreateBy(auth.getCreateBy());
        po.setCreateTime(auth.getCreateTime());
        po.setUpdateBy(auth.getUpdateBy());
        po.setUpdateTime(auth.getUpdateTime());
        po.setVersion(auth.getVersion());
        
        return po;
    }

    /**
     * 将持久化模型转换为领域模型
     * @param po 持久化模型
     * @return 领域模型
     */
    private FileAuth convertToDomain(FeFileManagerAuthPO po) {
        if (po == null) {
            return null;
        }
        
        return FileAuth.builder()
                .id(po.getId())
                .fileId(po.getFileId())
                .authType(po.getAuthType())
                .authObjId(po.getAuthObjId())
                .authObjName(po.getAuthObjName())
                .authObjType(po.getAuthObjType())
                .readAuth(po.getReadAuth())
                .downAuth(po.getDownAuth())
                .editAuth(po.getEditAuth())
                .delAuth(po.getDelAuth())
                .createAuth(po.getCreateAuth())
                .ownerAuth(po.getOwnerAuth())
                .loggerAuth(po.getLoggerAuth())
                .inheritFlag(po.getInheritFlag())
                .tenantCode(po.getTenantCode())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .version(po.getVersion())
                .build();
    }
}