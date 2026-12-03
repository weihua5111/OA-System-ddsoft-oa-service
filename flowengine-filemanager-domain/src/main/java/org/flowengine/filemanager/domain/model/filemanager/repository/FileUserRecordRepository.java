package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUserRecord;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 用户文件记录仓储接口
 *
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：用户文件记录的持久化操作（最近访问、常用文件、收藏）
 */
public interface FileUserRecordRepository {
    
    /**
     * 保存用户文件记录
     * @param record 用户文件记录
     * @return 保存后的记录
     */
    FileUserRecord save(FileUserRecord record);
    
    /**
     * 批量保存用户文件记录
     *
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：批量操作性能优化
     *
     * @param records 用户文件记录列表
     * @return 保存的记录数
     */
    int saveBatch(List<FileUserRecord> records);
    
    /**
     * 根据ID查询记录
     * @param id 记录ID
     * @return 用户文件记录
     */
    Optional<FileUserRecord> findById(Long id);
    
    /**
     * 查询用户指定类型的文件记录
     * @param userId 用户ID
     * @param type 记录类型（1-最近访问，2-常用文件，3-收藏）
     * @return 文件记录列表
     */
    List<FileUserRecord> findByUserIdAndType(String userId, int type);
    
    /**
     * 检查用户是否已收藏某文件
     * @param userId 用户ID
     * @param fileId 文件ID
     * @param type 记录类型
     * @return 是否存在
     */
    boolean existsByUserAndFileAndType(String userId, Long fileId, int type);
    
    /**
     * 删除记录
     * @param id 记录ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);
    
    /**
     * 根据用户、文件、类型删除记录
     * @param userId 用户ID
     * @param fileId 文件ID
     * @param type 记录类型
     * @return 删除的记录数
     */
    int deleteByUserAndFileAndType(String userId, Long fileId, int type);
    
    /**
     * 批量删除用户指定类型的记录
     *
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：批量操作性能优化
     *
     * @param userId 用户ID
     * @param fileIds 文件ID列表
     * @param type 记录类型
     * @return 删除的记录数
     */
    int deleteByUserAndFileIdsAndType(String userId, List<Long> fileIds, int type);
    
    /**
     * 更新记录
     * @param record 用户文件记录
     * @return 更新后的记录
     */
    FileUserRecord update(FileUserRecord record);
    
    /**
     * 查询用户收藏的文件ID列表
     * @param userId 用户ID
     * @return 文件ID列表
     */
    List<Long> findFavoriteFileIdsByUserId(String userId);
    
    /**
     * 查询用户最近访问的文件ID列表
     * @param userId 用户ID
     * @param limit 限制数量
     * @return 文件ID列表
     */
    List<Long> findRecentFileIdsByUserId(String userId, int limit);
    
    /**
     * 统计用户指定类型的记录数
     * @param userId 用户ID
     * @param type 记录类型
     * @return 记录数
     */
    int countByUserIdAndType(String userId, int type);
    
    /**
     * 查询用户常用文件ID列表
     * @param userId 用户ID
     * @return 文件ID列表
     */
    List<Long> findCommonUseFileIdsByUserId(String userId);

    /**
     * 本人对某文件的累计操作次数 +1。
     *
     * 「最近使用」不再按「访问过一次」收录，而是累计访问/编辑/分享/下载满
     * {@link FileUserRecord#RECENT_MIN_ACCESS} 次才上榜，否则列表会退化成操作流水。
     * 计数与 update_time 在同一条 UPDATE 里完成，避免并发下的读改写丢失。
     *
     * @param userId 用户ID
     * @param fileId 文件ID
     * @param type   记录类型（最近访问固定为 1）
     * @return 受影响行数；0 表示记录不存在，调用方需走新增
     */
    int incrementAccessCount(String userId, Long fileId, int type);

    /**
     * 统计达到收录阈值的最近使用数量。
     * 与列表查询口径一致（排除已删除文件），仅供侧栏计数使用。
     *
     * @param userId         用户ID
     * @param minAccessCount 收录阈值
     * @return 记录数
     */
    int countRecentWithMinAccess(String userId, int minAccessCount);

    /**
     * 分页查询达到收录阈值的最近使用（带文件详情）。
     *
     * @return 列结构由 SQL 决定，application 层仅做可见性过滤，不依赖任何 PO
     */
    List<Map<String, Object>> findRecentListWithMinAccess(String userId, int offset, int limit, int minAccessCount);

    /**
     * 查询用户全部最近访问（带阈值过滤与次数排序，无分页）。
     */
    List<Map<String, Object>> findAllRecentByUserId(String userId, int minAccessCount);

    /**
     * 分页查询最近访问（带文件详情，旧口径）。
     */
    List<Map<String, Object>> findRecentListWithFile(String userId, int offset, int limit);

    /**
     * 分页查询常用文件（带文件详情）。
     */
    List<Map<String, Object>> findCommonUseListWithFile(String userId, int offset, int limit);

    /**
     * 查询全部常用文件（带文件详情，无分页）。
     */
    List<Map<String, Object>> findAllCommonUseByUserId(String userId);

    /**
     * 分页查询收藏文件（带文件详情）。
     */
    List<Map<String, Object>> findFavoriteListWithFile(String userId, int offset, int limit);

    /**
     * 查询全部收藏文件（带文件详情，无分页）。
     */
    List<Map<String, Object>> findAllFavoriteByUserId(String userId);
}