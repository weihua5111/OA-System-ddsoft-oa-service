package org.flowengine.formanalysis.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.formanalysis.infrastructure.persistence.po.TrendAnalysisPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 趋势分析 Mapper 接口
 * 
 * 20260417-陈伟华-表单分析模块：趋势分析 MyBatis Mapper
 */
@Mapper
public interface TrendAnalysisMapper extends BaseMapper<TrendAnalysisPO> {

    @Select("SELECT * FROM fe_trend_analysis WHERE form_id = #{formId} AND del_flag = 0 ORDER BY create_time DESC")
    List<TrendAnalysisPO> selectByFormId(@Param("formId") Integer formId);

    @Select("SELECT * FROM fe_trend_analysis WHERE indicator_id = #{indicatorId} AND del_flag = 0 ORDER BY create_time DESC")
    List<TrendAnalysisPO> selectByIndicatorId(@Param("indicatorId") Integer indicatorId);

    @Select("SELECT * FROM fe_trend_analysis WHERE time_dimension = #{timeDimension} AND del_flag = 0 ORDER BY create_time DESC")
    List<TrendAnalysisPO> selectByTimeDimension(@Param("timeDimension") String timeDimension);

    @Select("SELECT * FROM fe_trend_analysis WHERE form_id = #{formId} AND start_time >= #{startTime} AND end_time <= #{endTime} AND del_flag = 0 ORDER BY start_time ASC")
    List<TrendAnalysisPO> selectByTimeRange(@Param("formId") Integer formId,
                                            @Param("startTime") LocalDateTime startTime,
                                            @Param("endTime") LocalDateTime endTime);

    @Select("SELECT COUNT(*) FROM fe_trend_analysis WHERE form_id = #{formId} AND del_flag = 0")
    long countByFormId(@Param("formId") Integer formId);
}