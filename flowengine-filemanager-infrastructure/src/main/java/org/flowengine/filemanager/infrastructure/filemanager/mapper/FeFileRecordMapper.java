package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.*;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileRecordPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 20260401-文件操作记录 Mapper
 * 对应oa-jees…系统：FileRecordDao
 * 
 * 注意：XML 中已定义 selectByFileId，其他方法使用注解
 */
@Mapper
public interface FeFileRecordMapper {

    /**
     * 20260401-插入记录
     */
    @Insert("INSERT INTO fe_file_record (file_id, file_name, file_type, file_full_path, record_type, record_info, " +
            "ip, device, operation_user_id, operation_user_name, file_parent_id, log_floor, log_parent_id, " +
            "open_log_type, edit_log_type, paste_log_type, del_log_type, read_flag, tenant_code, " +
            "del_flag, create_by, create_time, update_by, update_time) " +
            "VALUES (#{fileId}, #{fileName}, #{fileType}, #{fileFullPath}, #{recordType}, #{recordInfo}, " +
            "#{ip}, #{device}, #{operationUserId}, #{operationUserName}, #{fileParentId}, #{logFloor}, #{logParentId}, " +
            "#{openLogType}, #{editLogType}, #{pasteLogType}, #{delLogType}, #{readFlag}, #{tenantCode}, " +
            "#{delFlag}, #{createBy}, #{createTime}, #{updateBy}, #{updateTime})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(FeFileRecordPO po);

    /**
     * 20260401-更新记录（使用 XML 定义）
     */
    int updateById(FeFileRecordPO po);

    /**
     * 20260401-根据文件ID查询日志（使用 XML 定义）
     */
    List<FeFileRecordPO> selectByFileId(@Param("fileId") Long fileId);

    /**
     * 20260401-根据文件ID和类型查询日志
     */
    @Select("<script>" +
            "SELECT * FROM fe_file_record WHERE file_id = #{fileId} AND del_flag = '0' " +
            "<if test='logType != null'> AND record_type = CAST(#{logType} AS VARCHAR)</if> " +
            "ORDER BY create_time DESC" +
            "</script>")
    List<FeFileRecordPO> selectByFileIdAndType(@Param("fileId") Long fileId, @Param("logType") Integer logType);

    /**
     * 20261115-chenweihua：P2-10 异常行为告警——近 1 小时删除/下载超阈值的用户。
     * record_type 2=下载 7=删除；按操作者聚合，任一计数超阈值即返回。
     */
    @Select("SELECT operation_user_id AS \"userId\", " +
            "COUNT(*) FILTER (WHERE record_type = '7') AS \"delCount\", " +
            "COUNT(*) FILTER (WHERE record_type = '2') AS \"downCount\" " +
            "FROM fe_file_record " +
            "WHERE del_flag = '0' AND create_time >= CURRENT_TIMESTAMP - INTERVAL '1 hour' " +
            "AND record_type IN ('2', '7') " +
            "GROUP BY operation_user_id " +
            "HAVING COUNT(*) FILTER (WHERE record_type = '7') > #{threshold} " +
            "OR COUNT(*) FILTER (WHERE record_type = '2') > #{threshold}")
    List<Map<String, Object>> selectBulkOperationAlerts(@Param("threshold") int threshold);

    /**
     * 20260401-根据文件夹ID查询日志（包含子文件）
     */
    @Select("SELECT * FROM fe_file_record WHERE file_parent_id = #{fileId} AND del_flag = '0' ORDER BY create_time DESC")
    List<FeFileRecordPO> selectByFolderId(@Param("fileId") Long fileId);

    /**
     * 20260401-根据文件夹ID和类型查询日志
     */
    @Select("<script>" +
            "SELECT * FROM fe_file_record WHERE file_parent_id = #{fileId} AND del_flag = '0' " +
            "<if test='logType != null'> AND record_type = CAST(#{logType} AS VARCHAR)</if> " +
            "ORDER BY create_time DESC" +
            "</script>")
    List<FeFileRecordPO> selectByFolderIdAndType(@Param("fileId") Long fileId, @Param("logType") Integer logType);

    /**
     * ✅ 20260604-已对齐：根据文件夹ID和类型查询日志（分页）
     */
    @Select("<script>" +
            "SELECT * FROM fe_file_record WHERE file_parent_id = #{fileId} AND del_flag = '0' " +
            "<if test='logType != null'> AND record_type = CAST(#{logType} AS VARCHAR)</if> " +
            "ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}" +
            "</script>")
    List<FeFileRecordPO> selectByFolderIdAndTypePage(@Param("fileId") Long fileId, @Param("logType") Integer logType,
                                                      @Param("offset") int offset, @Param("limit") int limit);

    /**
     * ✅ 20260604-已对齐：统计文件夹日志数量
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM fe_file_record WHERE file_parent_id = #{fileId} AND del_flag = '0' " +
            "<if test='logType != null'> AND record_type = CAST(#{logType} AS VARCHAR)</if>" +
            "</script>")
    long countByFolderId(@Param("fileId") Long fileId, @Param("logType") Integer logType);

    /**
     * 20260401-查询根目录日志
     */
    @Select("<script>" +
            "SELECT * FROM fe_file_record WHERE file_parent_id IS NULL AND del_flag = '0' " +
            "<if test='logType != null'> AND record_type = CAST(#{logType} AS VARCHAR)</if> " +
            "ORDER BY create_time DESC" +
            "</script>")
    List<FeFileRecordPO> selectRootLogs(@Param("logType") Integer logType);

    /**
     * ✅ 20260604-已对齐：查询根目录日志（分页）
     */
    @Select("<script>" +
            "SELECT * FROM fe_file_record WHERE file_parent_id IS NULL AND del_flag = '0' " +
            "<if test='logType != null'> AND record_type = CAST(#{logType} AS VARCHAR)</if> " +
            "ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}" +
            "</script>")
    List<FeFileRecordPO> selectRootLogsPage(@Param("logType") Integer logType,
                                            @Param("offset") int offset, @Param("limit") int limit);

    /**
     * ✅ 20260604-已对齐：统计根目录日志数量
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM fe_file_record WHERE file_parent_id IS NULL AND del_flag = '0' " +
            "<if test='logType != null'> AND record_type = CAST(#{logType} AS VARCHAR)</if>" +
            "</script>")
    long countRootLogs(@Param("logType") Integer logType);

    /**
     * ✅ 20260604-已对齐：按类型统计根目录日志数量
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM fe_file_record WHERE file_parent_id IS NULL AND del_flag = '0' " +
            "<if test='startTime != null'> AND create_time &gt;= #{startTime}</if> " +
            "<if test='endTime != null'> AND create_time &lt;= #{endTime}</if> " +
            "AND record_type = CAST(#{logType} AS VARCHAR)" +
            "</script>")
    long countRootLogsByType(@Param("logType") Integer logType,
                             @Param("startTime") LocalDateTime startTime,
                             @Param("endTime") LocalDateTime endTime);

    /**
     * 20260401-分页查询
     */
    @Select("<script>" +
            "SELECT * FROM fe_file_record WHERE file_id = #{fileId} AND del_flag = '0' " +
            "<if test='logType != null'> AND record_type = CAST(#{logType} AS VARCHAR)</if> " +
            "ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}" +
            "</script>")
    List<FeFileRecordPO> selectPage(@Param("fileId") Long fileId, @Param("logType") Integer logType,
                                    @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260401-统计文件日志数量
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM fe_file_record WHERE file_id = #{fileId} AND del_flag = '0' " +
            "<if test='logType != null'> AND record_type = CAST(#{logType} AS VARCHAR)</if>" +
            "</script>")
    long countByFileId(@Param("fileId") Long fileId, @Param("logType") Integer logType);

    /**
     * 20260401-按类型统计
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM fe_file_record WHERE file_id = #{fileId} AND del_flag = '0' " +
            "<if test='startTime != null'> AND create_time &gt;= #{startTime}</if> " +
            "<if test='endTime != null'> AND create_time &lt;= #{endTime}</if> " +
            "AND record_type = CAST(#{logType} AS VARCHAR)" +
            "</script>")
    long countByType(@Param("fileId") Long fileId, @Param("logType") Integer logType,
                    @Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    /**
     * 20260401-获取热门文件
     */
    @Select("<script>" +
            "SELECT file_id, COUNT(*) as visit_count FROM fe_file_record " +
            "WHERE del_flag = '0' " +
            "<if test='startTime != null'> AND create_time &gt;= #{startTime}</if> " +
            "<if test='endTime != null'> AND create_time &lt;= #{endTime}</if> " +
            "GROUP BY file_id ORDER BY visit_count DESC LIMIT #{limit}" +
            "</script>")
    List<Map<String, Object>> selectHotFiles(@Param("limit") Integer limit,
                                       @Param("startTime") LocalDateTime startTime,
                                       @Param("endTime") LocalDateTime endTime);

    /**
     * 20260401-标记已读
     */
    @Update("UPDATE fe_file_record SET read_flag = '1', read_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int markAsRead(@Param("id") Long id);

    /**
     * 20260401-批量标记已读
     */
    @Update("<script>" +
            "UPDATE fe_file_record SET read_flag = '1', read_time = CURRENT_TIMESTAMP " +
            "WHERE id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    int batchMarkAsRead(@Param("ids") List<Long> ids);

    /**
     * 20260401-根据ID查询
     */
    @Select("SELECT * FROM fe_file_record WHERE id = #{id}")
    FeFileRecordPO selectById(@Param("id") Long id);

    /**
     * 20260907-chenweihua-根据ID删除记录（设置del_flag）
     */
    @Update("UPDATE fe_file_record SET del_flag = '1' WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 20260907-chenweihua-批量删除记录（设置del_flag）
     */
    @Update("<script>" +
            "UPDATE fe_file_record SET del_flag = '1' " +
            "WHERE id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    int deleteByIds(@Param("ids") List<Long> ids);

    // ==================== EmbedPreviewService 需要的扩展方法 ====================

    /**
     * 20260907-chenweihua-根据文件ID查询最近的记录
     */
    @Select("SELECT * FROM fe_file_record WHERE file_id = #{fileId} AND del_flag = '0' ORDER BY create_time DESC LIMIT #{limit}")
    List<FeFileRecordPO> findRecentByFileId(@Param("fileId") Long fileId, @Param("limit") int limit);

    /**
     * 20260907-chenweihua-根据用户ID查询未读记录
     */
    @Select("SELECT * FROM fe_file_record WHERE operation_user_id = #{userId} AND read_flag = '0' AND del_flag = '0' ORDER BY create_time DESC")
    List<FeFileRecordPO> findUnreadByUserId(@Param("userId") String userId);

    /**
     * 20260907-chenweihua-统计用户未读记录数量
     */
    @Select("SELECT COUNT(*) FROM fe_file_record WHERE operation_user_id = #{userId} AND read_flag = '0' AND del_flag = '0'")
    long countUnreadByUserId(@Param("userId") String userId);

    /**
     * 20260907-chenweihua-根据创建者查询最近的记录
     */
    @Select("SELECT * FROM fe_file_record WHERE create_by = #{createBy} AND del_flag = '0' ORDER BY create_time DESC LIMIT #{limit}")
    List<FeFileRecordPO> findRecentByCreateBy(@Param("createBy") String createBy, @Param("limit") int limit);

    /**
     * 20260907-chenweihua-根据创建者查询最近几天的记录
     */
    @Select("SELECT * FROM fe_file_record WHERE create_by = #{createBy} AND del_flag = '0' AND create_time >= CURRENT_DATE - INTERVAL '#{days} days' ORDER BY create_time DESC")
    List<FeFileRecordPO> findRecentDays(@Param("createBy") String createBy, @Param("days") int days);
}
