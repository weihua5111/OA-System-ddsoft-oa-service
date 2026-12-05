package org.flowengine.formanalysis.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.formanalysis.infrastructure.persistence.po.IndicatorConfigPO;

import java.util.List;

/**
 * 指标配置 Mapper 接口
 *
 * 表单分析模块：指标配置 MyBatis Mapper
 */
@Mapper
public interface IndicatorConfigMapper extends BaseMapper<IndicatorConfigPO> {

    @Select("SELECT * FROM fe_indicator_config WHERE form_id = #{formId} AND del_flag = 0 ORDER BY sort_order ASC, create_time DESC")
    List<IndicatorConfigPO> selectByFormId(@Param("formId") Integer formId);

    @Select("SELECT * FROM fe_indicator_config WHERE category_id = #{categoryId} AND del_flag = 0 ORDER BY sort_order ASC, create_time DESC")
    List<IndicatorConfigPO> selectByCategoryId(@Param("categoryId") String categoryId);

    @Select("SELECT * FROM fe_indicator_config WHERE warning_status = #{warningStatus} AND del_flag = 0 ORDER BY create_time DESC")
    List<IndicatorConfigPO> selectByWarningStatus(@Param("warningStatus") String warningStatus);

    @Select("SELECT * FROM fe_indicator_config WHERE #{userId} = ANY(string_to_array(COALESCE(follow_user_ids, ''), ',')) AND del_flag = 0 ORDER BY create_time DESC")
    List<IndicatorConfigPO> selectFollowedByUser(@Param("userId") String userId);

    @Select("SELECT * FROM fe_indicator_config WHERE indicator_code = #{indicatorCode} AND del_flag = 0 LIMIT 1")
    IndicatorConfigPO selectByIndicatorCode(@Param("indicatorCode") String indicatorCode);

    @Select("SELECT COUNT(*) FROM fe_indicator_config WHERE form_id = #{formId} AND del_flag = 0")
    long countByFormId(@Param("formId") Integer formId);

    @Select("SELECT COUNT(*) FROM fe_indicator_config WHERE warning_status = #{warningStatus} AND del_flag = 0")
    long countByWarningStatus(@Param("warningStatus") String warningStatus);

    @Select("SELECT COUNT(*) FROM fe_indicator_config WHERE #{userId} = ANY(string_to_array(COALESCE(follow_user_ids, ''), ',')) AND del_flag = 0")
    long countFollowedByUser(@Param("userId") String userId);
}