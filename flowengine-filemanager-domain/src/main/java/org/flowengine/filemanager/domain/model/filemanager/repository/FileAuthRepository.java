package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;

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
    Optional<FileAuth> findAuthByFileId(Long fileId);

    /**
     * 根据用户ID查询权限
     * @param userId 用户ID
     * @return 权限列表
     */
    List<FileAuth> findAuthByUserId(String userId);

    /**
     * 查询文件的所有权限记录
     * @param fileId 文件ID
     * @return 权限记录列表
     */
    List<FileAuth> findByFileId(Long fileId);

    /**
     * 查询用户在文件上的权限
     * @param fileId 文件ID
     * @param userId 用户ID
     * @param authType 权限类型
     * @return 权限记录
     */
    Optional<FileAuth> findUserAuth(Long fileId, String userId, String authType);

    /**
     * 根据文件ID删除权限
     * @param fileId 文件ID
     * @return 删除的记录数
     */
    int deleteByFileId(Long fileId);

    /**
     * 更新权限
     * @param auth 权限记录
     * @return 更新后的权限记录
     */
    FileAuth updateById(FileAuth auth);

    /**
     * 批量插入权限
     * @param auths 权限记录列表
     * @return 插入的记录数
     */
    int insertBatch(List<FileAuth> auths);

    /**
     * 保存权限
     * @param auth 权限记录
     * @return 保存后的权限记录
     */
    FileAuth save(FileAuth auth);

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