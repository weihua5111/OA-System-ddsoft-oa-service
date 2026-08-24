package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormVersionPO;

/**
 * 表单版本Mapper接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface FormVersionMapper extends BaseMapper<FormVersionPO> {

    /**
     * 根据表单ID和版本号查询
     */
    @Select("SELECT id, form_id, version, json, version_note, create_by, create_time, del_flag " +
            "FROM fe_wf_form_version WHERE form_id = #{formId} AND version = #{version} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    FormVersionPO selectByFormIdAndVersion(@Param("formId") Long formId, @Param("version") Integer version);

    /**
     * 获取表单版本历史
     */
    @Select("SELECT id, form_id, version, json, version_note, create_by, create_time, del_flag " +
            "FROM fe_wf_form_version WHERE form_id = #{formId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY version DESC")
    java.util.List<FormVersionPO> selectVersionHistory(@Param("formId") Long formId);

    /**
     * 获取表单的最大版本号
     */
    @Select("SELECT COALESCE(MAX(version), 0) FROM fe_wf_form_version " +
            "WHERE form_id = #{formId} AND (del_flag = 0 OR del_flag IS NULL)")
    Integer selectMaxVersion(@Param("formId") Long formId);
}
