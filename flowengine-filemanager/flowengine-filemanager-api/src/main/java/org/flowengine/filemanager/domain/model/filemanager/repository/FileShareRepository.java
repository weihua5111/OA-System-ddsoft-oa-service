package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare;

import java.util.List;
import java.util.Optional;

/**
 * 20260402-文件分享仓储接口
 *
 * 定义文件分享的领域仓储操作规范
 *
 * @author 陈伟华
 */
public interface FileShareRepository {

    // ==================== 基础 CRUD ====================

    /**
     * 20260402-根据ID查询分享
     *
     * @param id 分享ID
     * @return 文件分享
     */
    Optional<FileShare> findById(Long id);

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

    /**
     * 20260402-删除文件分享
     *
     * @param id 分享ID
     * @return true 表示删除成功
     */
    boolean deleteById(Long id);

    /**
     * 20260402-批量删除文件分享
     *
     * @param ids 分享ID列表
     * @return 删除数量
     */
    int deleteByIds(List<Long> ids);

    // ==================== 文件分享查询 ====================

    /**
     * 20260402-根据文件ID查询分享列表
     *
     * @param fileId 文件ID
     * @return 分享列表
     */
    List<FileShare> findByFileId(Long fileId);

    /**
     * 20260402-根据文件ID查询有效的分享
     *
     * @param fileId 文件ID
     * @return 有效的分享列表
     */
    List<FileShare> findValidByFileId(Long fileId);

    /**
     * 20260402-根据创建人查询分享列表
     *
     * @param createBy 创建人
     * @return 分享列表
     */
    List<FileShare> findByCreateBy(String createBy);

    /**
     * 20260402-根据创建人查询最近的分享
     *
     * @param createBy 创建人
     * @param limit 返回数量
     * @return 最近的分享列表
     */
    List<FileShare> findRecentByCreateBy(String createBy, int limit);

    /**
     * 20260402-根据分享类型查询
     *
     * @param shareType 分享类型
     * @return 分享列表
     */
    List<FileShare> findByShareType(String shareType);

    /**
     * 20260402-根据分享范围查询
     *
     * @param shareRange 分享范围
     * @return 分享列表
     */
    List<FileShare> findByShareRange(String shareRange);

    // ==================== 有效性查询 ====================

    /**
     * 20260402-查询所有有效分享
     *
     * @return 有效分享列表
     */
    List<FileShare> findAllValid();

    /**
     * 20260402-查询已过期的分享
     *
     * @return 过期分享列表
     */
    List<FileShare> findExpired();

    /**
     * 20260402-查询指定天数后即将过期的分享
     *
     * @param days 天数
     * @return 即将过期的分享列表
     */
    List<FileShare> findExpiringSoon(int days);

    // ==================== 统计查询 ====================

    /**
     * 20260402-统计文件的分享数量
     *
     * @param fileId 文件ID
     * @return 分享数量
     */
    long countByFileId(Long fileId);

    /**
     * 20260402-统计有效分享数量
     *
     * @param fileId 文件ID
     * @return 有效分享数量
     */
    long countValidByFileId(Long fileId);

    /**
     * 20260402-统计用户的分享数量
     *
     * @param createBy 创建人
     * @return 分享数量
     */
    long countByCreateBy(String createBy);

    /**
     * 20260402-统计总分享数量
     *
     * @return 总分享数量
     */
    long countAll();

    // ==================== 更新操作 ====================

    /**
     * 20260402-增加查看次数
     *
     * @param id 分享ID
     * @return true 表示更新成功
     */
    boolean incrementViewCount(Long id);

    /**
     * 20260402-更新分享权限
     *
     * @param id 分享ID
     * @param btnDown 是否允许下载
     * @param btnEdit 是否允许编辑
     * @param btnSaveas 是否允许另存为
     * @return true 表示更新成功
     */
    boolean updatePermissions(Long id, String btnDown, String btnEdit, String btnSaveas);

    /**
     * 20260402-更新过期时间
     *
     * @param id 分享ID
     * @param expireTime 过期时间
     * @return true 表示更新成功
     */
    boolean updateExpireTime(Long id, java.time.LocalDateTime expireTime);

    /**
     * 20260402-更新密码
     *
     * @param id 分享ID
     * @param password 密码
     * @return true 表示更新成功
     */
    boolean updatePassword(Long id, String password);

    /**
     * 20260402-移除密码
     *
     * @param id 分享ID
     * @return true 表示更新成功
     */
    boolean removePassword(Long id);

    // ==================== 清理操作 ====================

    /**
     * 20260402-清理过期分享
     *
     * @return 删除数量
     */
    int cleanExpired();

    /**
     * 20260402-清理指定文件的分享
     *
     * @param fileId 文件ID
     * @return 删除数量
     */
    int cleanByFileId(Long fileId);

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
