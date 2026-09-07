package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShareUser;

import java.util.List;
import java.util.Optional;

/**
 * 文件分享用户仓储接口
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：文件分享用户的持久化操作，不包含业务逻辑
 */
public interface FileShareUserRepository {

    /**
     * 标记分享为已读
     * @param shareId 分享ID
     * @param userId 用户ID
     * @return 更新的记录数
     */
    int markRead(Long shareId, String userId);

    /**
     * 查询分享的用户列表
     * @param shareId 分享ID
     * @return 分享用户列表
     */
    List<FileShareUser> findByShareId(Long shareId);

    /**
     * 查询用户在分享中的记录
     * @param shareId 分享ID
     * @param userId 用户ID
     * @return 分享用户记录
     */
    Optional<FileShareUser> findByUserAndShare(Long shareId, String userId);

    /**
     * 批量插入分享用户
     * @param shareUsers 分享用户列表
     * @return 插入的记录数
     */
    int insertBatch(List<FileShareUser> shareUsers);

    /**
     * 插入分享用户
     * @param shareUser 分享用户
     * @return 插入的记录数
     */
    int insert(FileShareUser shareUser);

    /**
     * 删除分享用户关联
     * @param shareId 分享ID
     * @return 删除的记录数
     */
    int deleteByShareId(Long shareId);

    /**
     * 删除过期分享的用户关联记录
     * @return 删除的记录数
     */
    int deleteByExpiredShares();

    /**
     * 删除文件已删除分享的用户关联记录
     * @return 删除的记录数
     */
    int deleteByFileNotExistsShares();
}
