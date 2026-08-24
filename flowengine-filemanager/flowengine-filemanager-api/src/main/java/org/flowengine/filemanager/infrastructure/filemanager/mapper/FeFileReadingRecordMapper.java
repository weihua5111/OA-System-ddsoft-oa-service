package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileReadingRecordPO;

import java.util.List;
import java.util.Map;

/**
 * 20260603-文件阅读记录 Mapper
 */
@Mapper
public interface FeFileReadingRecordMapper {

    /**
     * 20260603-根据ID查询
     */
    @Select("SELECT * FROM fe_file_reading_record WHERE id = #{id} AND del_flag = '0'")
    FeFileReadingRecordPO selectById(@Param("id") Long id);

    /**
     * 20260603-查询用户未完成的阅读记录
     */
    @Select("SELECT * FROM fe_file_reading_record WHERE user_id = #{userId} AND file_id = #{fileId} AND read_status != '3' AND del_flag = '0' ORDER BY create_time DESC LIMIT 1")
    FeFileReadingRecordPO selectUnfinishedRecord(@Param("userId") String userId, @Param("fileId") Long fileId);

    /**
     * 20260603-分页查询用户的阅读历史
     */
    List<FeFileReadingRecordPO> selectReadingHistory(@Param("userId") String userId,
                                                     @Param("fileId") Long fileId,
                                                     @Param("fileName") String fileName,
                                                     @Param("startDate") String startDate,
                                                     @Param("endDate") String endDate,
                                                     @Param("offset") int offset,
                                                     @Param("limit") int limit);

    /**
     * 20260603-查询用户的阅读历史总数
     */
    int selectReadingHistoryCount(@Param("userId") String userId,
                                  @Param("fileId") Long fileId,
                                  @Param("fileName") String fileName,
                                  @Param("startDate") String startDate,
                                  @Param("endDate") String endDate);

    /**
     * 20260603-查询文件的所有阅读记录（管理端用）
     */
    List<FeFileReadingRecordPO> selectByFileId(@Param("fileId") Long fileId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260603-查询文件的所有阅读记录总数
     */
    int countByFileId(@Param("fileId") Long fileId);

    /**
     * 20260603-插入阅读记录
     */
    int insert(FeFileReadingRecordPO po);

    /**
     * 20260603-更新阅读记录（结束阅读）
     */
    int updateById(FeFileReadingRecordPO po);

    /**
     * 20260603-更新阅读状态
     */
    @Update("UPDATE fe_file_reading_record SET read_status = #{status}, update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int updateReadStatus(@Param("id") Long id, @Param("status") String status);

    /**
     * 20260603-逻辑删除
     */
    @Update("UPDATE fe_file_reading_record SET del_flag = '1', update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 20260603-统计用户总阅读时长
     */
    @Select("SELECT COALESCE(SUM(read_duration), 0) FROM fe_file_reading_record WHERE user_id = #{userId} AND del_flag = '0'")
    Integer sumReadDurationByUserId(@Param("userId") String userId);

    /**
     * 20260603-统计用户阅读文件数
     */
    @Select("SELECT COUNT(DISTINCT file_id) FROM fe_file_reading_record WHERE user_id = #{userId} AND del_flag = '0'")
    Integer countReadFilesByUserId(@Param("userId") String userId);

    /**
     * 20260603-统计文件被阅读次数
     */
    @Select("SELECT COUNT(*) FROM fe_file_reading_record WHERE file_id = #{fileId} AND del_flag = '0'")
    Integer countReadTimesByFileId(@Param("fileId") Long fileId);

    /**
     * 20260603-查询用户最近阅读记录
     */
    List<FeFileReadingRecordPO> selectRecentByUserId(@Param("userId") String userId, @Param("limit") int limit);

    /**
     * 20260603-按日期统计阅读数量
     */
    List<Map<String, Object>> selectDailyReadingStats(@Param("userId") String userId, @Param("days") int days);

    /**
     * 20260603-按文件类型统计阅读数量
     */
    List<Map<String, Object>> selectReadingStatsByFileType(@Param("userId") String userId);
}
