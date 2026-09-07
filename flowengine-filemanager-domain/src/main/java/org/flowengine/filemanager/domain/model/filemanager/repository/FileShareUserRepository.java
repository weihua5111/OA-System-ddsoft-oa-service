package org.flowengine.filemanager.domain.model.filemanager.repository;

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
}
