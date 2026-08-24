package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Insert;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormFieldAttriLinkPO;

import java.util.List;

/**
 * 表单字段属性链接Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface FormFieldAttriLinkMapper extends BaseMapper<FormFieldAttriLinkPO> {

    /**
     * 根据流程定义ID查询字段属性链接列表
     */
    @Select("<script>" +
            "SELECT * FROM fe_wf_form_field_link " +
            "WHERE definition_id = #{definitionId} AND del_flag = 0 " +
            "</script>")
    List<FormFieldAttriLinkPO> selectByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 根据ID查询字段属性链接
     */
    @Select("<script>" +
            "SELECT * FROM fe_wf_form_field_link " +
            "WHERE link_id = #{linkId} AND del_flag = 0 " +
            "</script>")
    FormFieldAttriLinkPO selectById(@Param("linkId") Long linkId);

    /**
     * 根据步骤ID查询字段属性链接列表
     */
    @Select("<script>" +
            "SELECT * FROM fe_wf_form_field_link " +
            "WHERE step_id = #{stepId} AND del_flag = 0 " +
            "</script>")
    List<FormFieldAttriLinkPO> selectByStepId(@Param("stepId") Long stepId);

    /**
     * 根据表单ID查询字段属性链接列表
     */
    @Select("<script>" +
            "SELECT * FROM fe_wf_form_field_link " +
            "WHERE form_id = #{formId} AND del_flag = 0 " +
            "</script>")
    List<FormFieldAttriLinkPO> selectByFormId(@Param("formId") String formId);

    /**
     * 根据流程定义ID和表单ID查询字段属性链接列表
     */
    @Select("<script>" +
            "SELECT * FROM fe_wf_form_field_link " +
            "WHERE definition_id = #{definitionId} AND form_id = #{formId} AND del_flag = 0 " +
            "</script>")
    List<FormFieldAttriLinkPO> selectByDefinitionIdAndFormId(
            @Param("definitionId") String definitionId,
            @Param("formId") String formId);

    /**
     * 根据流程定义ID删除字段属性链接（编辑删除）
     */
    @Update("<script>" +
            "UPDATE fe_wf_form_field_link SET del_flag = 1 " +
            "WHERE definition_id = #{definitionId} " +
            "</script>")
    int deleteByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 批量插入字段属性链接
     */
    @Insert("<script>" +
            "INSERT INTO fe_wf_form_field_link (link_id, definition_id, step_id, proc_id, form_id, " +
            "field_name, field_label, field_type, attribute_name, attribute_value, link_type, " +
            "link_expression, is_visible, is_editable, is_required, validation_rule, " +
            "default_value, placeholder, tooltip, create_by, create_time, update_by, update_time, " +
            "del_flag, remark) " +
            "VALUES " +
            "<foreach collection='list' item='item' separator=','>" +
            "(#{item.linkId}, #{item.definitionId}, #{item.stepId}, #{item.procId}, #{item.formId}, " +
            "#{item.fieldName}, #{item.fieldLabel}, #{item.fieldType}, #{item.attributeName}, " +
            "#{item.attributeValue}, #{item.linkType}, #{item.linkExpression}, #{item.isVisible}, " +
            "#{item.isEditable}, #{item.isRequired}, #{item.validationRule}, #{item.defaultValue}, " +
            "#{item.placeholder}, #{item.tooltip}, #{item.createBy}, #{item.createTime}, " +
            "#{item.updateBy}, #{item.updateTime}, #{item.delFlag}, #{item.remark})" +
            "</foreach>" +
            "</script>")
    int batchInsert(@Param("list") List<FormFieldAttriLinkPO> list);

    /**
     * 根据步骤ID删除字段属性链接（编辑删除）
     */
    @Update("<script>" +
            "UPDATE fe_wf_form_field_link SET del_flag = 1 " +
            "WHERE step_id = #{stepId} " +
            "</script>")
    int deleteByStepId(@Param("stepId") Long stepId);
}
