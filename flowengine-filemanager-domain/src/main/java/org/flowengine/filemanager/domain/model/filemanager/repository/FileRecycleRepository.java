package org.flowengine.filemanager.domain.model.filemanager.repository;

import java.util.List;
import java.util.Map;

/**
 * 文件回收站仓储接口
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：文件回收站的持久化操作，不包含业务逻辑
 */
public interface FileRecycleRepository {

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
     * @param deleteBy 删除者
     * @param offset 偏移量
     * @param pageSize 页面大小
     * @return 回收站记录列表
     */
    List<Map<String, Object>> selectRecycleList(String deleteBy, int offset, int pageSize);

    /**
     * 查询回收站记录总数
     * @param deleteBy 删除者
     * @return 记录总数
     */
    int selectRecycleCount(String deleteBy);

    /**
     * 查询所有回收站记录
     * @return 所有回收站记录
     */
    List<Map<String, Object>> selectAllRecycleRecords();

    /**
     * 查询用户的回收站记录
     * @param deleteBy 删除者
     * @param offset 偏移量
     * @param pageSize 页面大小
     * @return 回收站记录列表
     */
    List<Map<String, Object>> selectRecycleListByUser(String deleteBy, int offset, int pageSize);

    /**
     * 删除所有回收站记录
     * @return 删除的记录数
     */
    int deleteAllRecycleRecords();

    /**
     * 删除指定用户的所有回收站记录
     * @param deleteBy 删除者
     * @return 删除的记录数
     */
    int deleteAllByUserId(String deleteBy);

    /**
     * 插入回收站记录
     * @param record 回收站记录
     * @return 插入的记录数
     */
    int insert(Map<String, Object> record);

    /**
     * 批量插入回收站记录
     * @param records 回收站记录列表
     * @return 插入的记录数
     */
    int insertBatch(List<Map<String, Object>> records);

    /**
     * 删除过期记录
     * @return 删除的记录数
     */
    int deleteExpired();

    /**
     * 20261115-chenweihua：P0-01 查询已到期的回收站记录（分批）
     * @param limit 单批上限
     * @return 到期记录列表
     */
    List<Map<String, Object>> selectExpired(int limit);

    /**
     * 根据ID删除回收站记录
     * @param id 记录ID
     * @return 删除的记录数
     */
    int deleteById(Long id);
}
