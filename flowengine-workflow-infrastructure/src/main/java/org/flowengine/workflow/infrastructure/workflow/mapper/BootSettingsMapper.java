package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.BootSettingsPO;

/**
 * 引导配置Mapper - 与j前端 trunk 100%对齐
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface BootSettingsMapper extends BaseMapper<BootSettingsPO> {

    /**
     * 根据流程定义ID查询引导配置 - 与j前端逻辑一致
     */
    @Select("SELECT id, definition_id, boot_create_status, tradition_create_status, " +
            "boot_create_value, tradition_create_value, css, tab_css, " +
            "title, content, background_picture, head_setting, tab_setting, right_setting, " +
            "create_by, create_time, update_by, update_time " +
            "FROM fe_wf_guide_config " +
            "WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL)")
    BootSettingsPO selectByFlowId(@Param("definitionId") String definitionId);

    /**
     * 更新引导配置 - 与j前端逻辑一致
     */
    @Update("<script>" +
            "UPDATE fe_wf_guide_config SET " +
            "boot_create_status = #{bootCreateStatus}, " +
            "tradition_create_status = #{traditionCreateStatus}, " +
            "boot_create_value = #{bootCreateValue}, " +
            "tradition_create_value = #{traditionCreateValue}, " +
            "css = #{css}, " +
            "tab_css = #{tabCss}, " +
            "title = #{title}, " +
            "content = #{content}, " +
            "background_picture = #{backgroundPicture}, " +
            "head_setting = #{headSetting}, " +
            "tab_setting = #{tabSetting}, " +
            "right_setting = #{rightSetting}, " +
            "update_by = #{updateBy}, " +
            "update_time = #{updateTime} " +
            "WHERE id = #{id}" +
            "</script>")
    int updateById(BootSettingsPO po);

    /**
     * 新增引导配置 - 与j前端逻辑一致
     */
    @Insert("<script>" +
            "INSERT INTO fe_wf_guide_config (" +
            "definition_id, boot_create_status, tradition_create_status, " +
            "boot_create_value, tradition_create_value, css, tab_css, " +
            "title, content, background_picture, head_setting, tab_setting, right_setting, " +
            "is_enabled, del_flag, create_by, create_time, update_by, update_time) " +
            "VALUES (" +
            "#{definitionId}, #{bootCreateStatus}, #{traditionCreateStatus}, " +
            "#{bootCreateValue}, #{traditionCreateValue}, #{css}, #{tabCss}, " +
            "#{title}, #{content}, #{backgroundPicture}, #{headSetting}, #{tabSetting}, #{rightSetting}, " +
            "1, 0, #{createBy}, #{createTime}, #{updateBy}, #{updateTime})" +
            "</script>")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(BootSettingsPO po);

    /**
     * 删除引导配置 - 逻辑删除
     */
    @Update("UPDATE fe_wf_guide_config SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 物理删除：根据流程定义ID（definition_id）删除引导配置（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_guide_config WHERE definition_id = #{definitionId}")
    int deleteByDefinitionId(@Param("definitionId") String definitionId);
}
