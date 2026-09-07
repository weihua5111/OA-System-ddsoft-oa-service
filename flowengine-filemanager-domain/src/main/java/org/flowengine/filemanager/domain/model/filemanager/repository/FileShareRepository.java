package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare;

import java.util.List;
import java.util.Optional;

/**
 * 文件分享仓储接口
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 定义文件分享的领域仓储操作规范
 */
public interface FileShareRepository {

    // ==================== 基础 CRUD ====================

    /**
     * 20260402-根据分享码查询分享
     *
     * @param shareCode 分享码
     * @return 文件分享
     */
    Optional<FileShare> findByShareCode(String shareCode);

    /**
     * 20260402-保存文件分享
     *
     * @param fileShare 文件分享聚合根
     * @return 保存后的文件分享
     */
    FileShare save(FileShare fileShare);

    // ==================== 清理操作 ====================

    /**
     * 20260402-清理过期分享
     *
     * @return 删除数量
     */
    int cleanExpired();

    // ==================== 分享码操作 ====================

    /**
     * 20260402-检查分享码是否存在
     *
     * @param shareCode 分享码
     * @return true 表示存在
     */
    boolean existsByShareCode(String shareCode);

    /**
     * 20260402-生成唯一的分享码
     *
     * @return 唯一的分享码
     */
    String generateUniqueShareCode();
}
