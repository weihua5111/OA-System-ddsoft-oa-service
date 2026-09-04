package org.flowengine.filemanager.domain.model.filemanager.repository;

import java.util.List;
import java.util.Map;

/**
 * 文件回收站仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：文件回收站的持久化操作，不包含业务逻辑
 */
public interface FileRecycleRepository {

    /**
     * 插入回收站记录
     * @param record 回收站记录数据
     * @return 插入的记录数
     */
    int insert(Map<String, Object> record);

    /**
     * 根据文件ID删除回收站记录
     * @param fileId 文件ID
     * @return 删除的记录数
     */
    int deleteByFileId(Long fileId);

    /**
     * 根据文件ID查询回收站记录
     * @param fileId 文件ID
     * @return 回收站记录
     */
    Map<String, Object> selectByFileId(Long fileId);

    /**
     * 查询回收站列表
     * @param userId 用户ID
     * @param offset 偏移量
     * @param pageSize 页面大小
     * @return 回收站记录列表
     */
    List<Map<String, Object>> selectRecycleList(String userId, int offset, int pageSize);

    /**
     * 查询回收站记录总数
     * @param userId 用户ID
     * @return 记录总数
     */
    int selectRecycleCount(String userId);

    /**
     * 查询所有回收站记录
     * @return 所有回收站记录
     */
    List<Map<String, Object>> selectAllRecycleRecords();

    /**
     * 查询用户的回收站记录
     * @param userId 用户ID
     * @param offset 偏移量
     * @param pageSize 页面大小
     * @return 回收站记录列表
     */
    List<Map<String, Object>> selectRecycleListByUser(String userId, int offset, int pageSize);

    /**
     * 删除所有回收站记录
     * @return 删除的记录数
     */
    int deleteAllRecycleRecords();

    /**
     * 删除指定用户的所有回收站记录
     * @param userId 用户ID
     * @return 删除的记录数
     */
    int deleteAllByUserId(String userId);
}
