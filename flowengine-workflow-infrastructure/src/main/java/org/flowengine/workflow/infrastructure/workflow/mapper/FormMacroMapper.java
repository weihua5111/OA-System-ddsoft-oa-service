package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormMacroPO;

import java.util.List;

/**
 * 表单宏 Mapper
 *
 * 开发时间：2026-09-11
 * 作者：chenweihua
 */
@Mapper
public interface FormMacroMapper extends BaseMapper<FormMacroPO> {

    @Select("SELECT * FROM fe_wf_form_macro WHERE del_flag = 0 ORDER BY create_time DESC")
    List<FormMacroPO> selectActiveList();

    @Select("SELECT * FROM fe_wf_form_macro WHERE macro_id = #{macroId} AND del_flag = 0 LIMIT 1")
    FormMacroPO selectByMacroId(@Param("macroId") String macroId);

    @Update("UPDATE fe_wf_form_macro SET del_flag = 1, update_by = #{userId}, update_time = CURRENT_TIMESTAMP "
            + "WHERE macro_id = #{macroId} AND del_flag = 0")
    int softDeleteByMacroId(@Param("macroId") String macroId, @Param("userId") String userId);
}
