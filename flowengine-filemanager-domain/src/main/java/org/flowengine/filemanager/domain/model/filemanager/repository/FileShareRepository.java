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
     * 根据ID查询分享
     *
     * @param id 分享ID
     * @return 文件分享
     */
    Optional<FileShare> findById(Long id);

    /**
     * 20260402-保存文件分享
     *
     * @param fileShare 文件分享聚合根
     * @return 保存后的文件分享
     */
    FileShare save(FileShare fileShare);

    /**
     * 更新文件分享
     *
     * @param fileShare 文件分享聚合根
     * @return 更新后的文件分享
     */
    FileShare update(FileShare fileShare);

    /**
     * 根据ID删除分享
     *
     * @param id 分享ID
     * @return 删除的记录数
     */
    int deleteById(Long id);

    /**
     * 根据文件ID删除分享
     *
     * @param fileId 文件ID
     * @return 删除的记录数
     */
    int deleteByFileId(Long fileId);

    // ==================== 查询操作 ====================

    /**
     * 查询用户创建的分享列表
     *
     * @param userId 用户ID
     * @return 分享列表
     */
    List<FileShare> findByUserId(String userId);

    /**
     * 查询文件的分享列表
     *
     * @param fileId 文件ID
     * @return 分享列表
     */
    List<FileShare> findByFileId(Long fileId);

    /**
     * 20261005-chenweihua-查询包含指定文件的未删除分享（单文件 file_id 或批量 file_ids）
     * 用于 P0-3 下载越权校验；批量分享的 file_ids 形如 "1,2,3"，可精确匹配。
     *
     * @param fileId 文件ID
     * @return 分享列表
     */
    List<FileShare> findSharesContainingFile(Long fileId);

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

    // ==================== EmbedPreviewService 需要的扩展方法 ====================

    /**
     * 20260907-更新分享权限
     *
     * @param id 分享ID
     * @param readAuth 读权限
     * @param downloadAuth 下载权限
     * @param editAuth 编辑权限
     * @return 更新数量
     */
    int updatePermissions(Long id, String readAuth, String downloadAuth, String editAuth);

    /**
     * 20260907-根据创建者查询最近的分享
     *
     * @param createBy 创建者
     * @param limit 限制数量
     * @return 分享列表
     */
    List<FileShare> findRecentByCreateBy(String createBy, int limit);

    /**
     * 20260907-查询文件的有效分享
     *
     * @param fileId 文件ID
     * @return 有效分享列表
     */
    List<FileShare> findValidByFileId(Long fileId);

    // ==================== 20260910-chenweihua-分享业务扩展 ====================

    /**
     * 20260910-chenweihua-按分享码查询分享文件列表
     *
     * @param shareCode 分享码
     * @return 文件列表
     */
    List<java.util.Map<String, Object>> selectShareFiles(String shareCode);

    /**
     * 20261111-chenweihua-免登录分享：按分享码查根节点文件列表
     * <p>与 {@link #selectShareFiles} 的差别只有一处——不返回 file_href / file_path，
     * 未登录访客不需要知道服务端物理路径，匿名下载统一按 fileId 走分享校验接口。</p>
     *
     * @param shareCode 分享码
     * @return 分享根节点列表（id / fileName / fileSize / fileType / fileSuffix / fileNum）
     */
    List<java.util.Map<String, Object>> selectAnonShareFiles(String shareCode);

    /**
     * 20261111-chenweihua-免登录分享：查目录的下一层子项
     * <p>不带 owner 过滤，权限完全由调用方的「是否落在分享范围内」校验决定，
     * 因此只服务于匿名分享链路，不要给登录态列表复用。</p>
     *
     * @param parentId 父目录 ID
     * @return 子项列表（同上，另含 fileParentId / fileFloor），目录排在文件之前
     */
    List<java.util.Map<String, Object>> selectAnonShareChildren(Long parentId);

    /**
     * 20260910-chenweihua-查询我发起的分享（分页）
     *
     * @param createBy 创建人
     * @param offset 偏移量
     * @param limit 条数
     * @return 分享列表
     */
    List<java.util.Map<String, Object>> selectMyShareList(String createBy, int offset, int limit);

    /**
     * 20260910-chenweihua-查询发给我的分享（分页）
     *
     * @param userId 用户ID
     * @param offset 偏移量
     * @param limit 条数
     * @return 分享列表
     */
    List<java.util.Map<String, Object>> selectToMeShareList(String userId, int offset, int limit);

    /**
     * 20261005-chenweihua-统计发给我的未读分享数（不分页）
     *
     * @param userId 用户ID
     * @return 未读分享条数，无未读时返回 0
     */
    long countUnReadToMeShare(String userId);

    /**
     * 20261026-chenweihua-统计我发起的分享数（侧栏计数，与 selectMyShareList 同口径）
     *
     * @param createBy 创建人
     * @return 分享数，无数据返回 0
     */
    long countMyShare(String createBy);

    /**
     * 20261026-chenweihua-统计发给我的分享数（侧栏计数，与 selectToMeShareList 同口径）
     *
     * @param userId 用户ID
     * @return 分享数，无数据返回 0
     */
    long countToMeShare(String userId);

    /**
     * 20260910-chenweihua-增加分享浏览次数
     *
     * @param shareCode 分享码
     * @return 更新行数
     */
    int incrementViewCount(String shareCode);

    /**
     * 20260910-chenweihua-按分享码删除分享
     *
     * @param shareCode 分享码
     * @return 删除行数
     */
    int deleteByShareCode(String shareCode);

    /**
     * 20260910-chenweihua-删除文件已不存在的分享
     *
     * @return 删除行数
     */
    int deleteByFileNotExists();

    /**
     * 20260910-chenweihua-统计过期分享数量
     *
     * @return 数量
     */
    int countExpired();

    /**
     * 20260910-chenweihua-统计文件已删除的分享数量
     *
     * @return 数量
     */
    int countByFileNotExists();
}
