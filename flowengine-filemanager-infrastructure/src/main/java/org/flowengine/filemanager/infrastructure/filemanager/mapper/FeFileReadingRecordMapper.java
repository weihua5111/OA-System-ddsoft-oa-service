package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileReadingRecordPO;

import java.util.List;
import java.util.Map;

/**
 * Mapper
 */
@Mapper
public interface FeFileReadingRecordMapper extends BaseMapper<FeFileReadingRecordPO> {

    /**
     */
    @Select("SELECT * FROM fe_file_reading_record WHERE id = #{id} AND del_flag = '0'")
    FeFileReadingRecordPO selectById(@Param("id") Long id);

    /**
     */
    @Select("SELECT * FROM fe_file_reading_record WHERE user_id = #{userId} AND file_id = #{fileId} AND read_status != '3' AND del_flag = '0' ORDER BY create_time DESC LIMIT 1")
    FeFileReadingRecordPO selectUnfinishedRecord(@Param("userId") String userId, @Param("fileId") Long fileId);

    /**
     */
    List<FeFileReadingRecordPO> selectReadingHistory(@Param("userId") String userId,
                                                     @Param("fileId") Long fileId,
                                                     @Param("fileName") String fileName,
                                                     @Param("startDate") String startDate,
                                                     @Param("endDate") String endDate,
                                                     @Param("offset") int offset,
                                                     @Param("limit") int limit);

    /**
     */
    int selectReadingHistoryCount(@Param("userId") String userId,
                                  @Param("fileId") Long fileId,
                                  @Param("fileName") String fileName,
                                  @Param("startDate") String startDate,
                                  @Param("endDate") String endDate);

    /**
     */
    List<FeFileReadingRecordPO> selectByFileId(@Param("fileId") Long fileId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     */
    int countByFileId(@Param("fileId") Long fileId);

    /**
     */
    @Update("UPDATE fe_file_reading_record SET read_status = #{status}, update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int updateReadStatus(@Param("id") Long id, @Param("status") String status);

    /**
     */
    @Update("UPDATE fe_file_reading_record SET del_flag = '1', update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     */
    @Select("SELECT COALESCE(SUM(read_duration), 0) FROM fe_file_reading_record WHERE user_id = #{userId} AND del_flag = '0'")
    Integer sumReadDurationByUserId(@Param("userId") String userId);

    /**
     */
    @Select("SELECT COUNT(DISTINCT file_id) FROM fe_file_reading_record WHERE user_id = #{userId} AND del_flag = '0'")
    Integer countReadFilesByUserId(@Param("userId") String userId);

    /**
     */
    @Select("SELECT COUNT(*) FROM fe_file_reading_record WHERE file_id = #{fileId} AND del_flag = '0'")
    Integer countReadTimesByFileId(@Param("fileId") Long fileId);

    /**
     */
    List<FeFileReadingRecordPO> selectRecentByUserId(@Param("userId") String userId, @Param("limit") int limit);

    /**
     */
    List<Map<String, Object>> selectDailyReadingStats(@Param("userId") String userId, @Param("days") int days);

    /**
     */
    List<Map<String, Object>> selectReadingStatsByFileType(@Param("userId") String userId);
}
