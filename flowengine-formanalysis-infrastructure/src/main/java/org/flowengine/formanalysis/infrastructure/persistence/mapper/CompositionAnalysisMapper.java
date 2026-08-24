package org.flowengine.formanalysis.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.formanalysis.infrastructure.persistence.po.CompositionAnalysisPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 组成分析 Mapper 接口
 * 
 * 20260417-陈伟华-表单分析模块：组成分析 MyBatis Mapper
 */
@Mapper
public interface CompositionAnalysisMapper extends BaseMapper<CompositionAnalysisPO> {

    @Select("SELECT * FROM fe_composition_analysis WHERE form_id = #{formId} AND del_flag = 0 ORDER BY create_time DESC")
    List<CompositionAnalysisPO> selectByFormId(@Param("formId") Integer formId);

    @Select("SELECT * FROM fe_composition_analysis WHERE report_id = #{reportId} AND del_flag = 0 ORDER BY create_time DESC")
    List<CompositionAnalysisPO> selectByReportId(@Param("reportId") Integer reportId);

    @Select("SELECT * FROM fe_composition_analysis WHERE form_id = #{formId} AND start_time >= #{startTime} AND end_time <= #{endTime} AND del_flag = 0 ORDER BY start_time ASC")
    List<CompositionAnalysisPO> selectByTimeRange(@Param("formId") Integer formId,
                                                  @Param("startTime") LocalDateTime startTime,
                                                  @Param("endTime") LocalDateTime endTime);

    @Select("SELECT COUNT(*) FROM fe_composition_analysis WHERE form_id = #{formId} AND del_flag = 0")
    long countByFormId(@Param("formId") Integer formId);
}