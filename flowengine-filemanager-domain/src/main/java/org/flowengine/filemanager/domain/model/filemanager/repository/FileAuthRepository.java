package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;

import java.util.List;
import java.util.Optional;

/**
 * 文件权限仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：文件权限的持久化操作，不包含业务逻辑
 */
public interface FileAuthRepository {

    /**
     * 根据文件ID查询权限
     * @param fileId 文件ID
     * @return 权限记录，不存在时返回空
     */
    Optional<FileRecord> findAuthByFileId(Long fileId);

    /**
     * 根据用户ID查询权限
     * @param userId 用户ID
     * @return 权限列表
     */
    List<FileRecord> findAuthByUserId(String userId);

    /**
     * 保存权限
     * @param auth 权限记录
     * @return 保存后的权限记录
     */
    FileRecord save(FileRecord auth);

    /**
     * 删除权限
     * @param id 权限ID
     */
    void deleteById(Long id);

    /**
     * 批量删除权限
     * @param ids 权限ID列表
     */
    void deleteByIds(List<Long> ids);
}