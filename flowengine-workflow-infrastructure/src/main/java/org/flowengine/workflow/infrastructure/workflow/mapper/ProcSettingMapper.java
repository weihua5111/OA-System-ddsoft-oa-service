package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcSettingPO;

import java.util.List;

/**
 * 流程设置Mapper接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface ProcSettingMapper extends BaseMapper<ProcSettingPO> {

    /**
     * 根据流程定义Key查询设置列表
     */
    @Select("SELECT id, proc_def_key, proc_def_name, setting_type, setting_key, setting_value, " +
            "setting_json, status, tenant_id, create_by, create_time, update_by, update_time, " +
            "del_flag, remark FROM fe_wf_setting " +
            "WHERE proc_def_key = #{procDefKey} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY setting_type, setting_key")
    List<ProcSettingPO> selectByProcDefKey(@Param("procDefKey") String procDefKey);

    /**
     * 根据流程定义Key和设置类型查询
     */
    @Select("SELECT id, proc_def_key, proc_def_name, setting_type, setting_key, setting_value, " +
            "setting_json, status, tenant_id, create_by, create_time, update_by, update_time, " +
            "del_flag, remark FROM fe_wf_setting " +
            "WHERE proc_def_key = #{procDefKey} AND setting_type = #{settingType} " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY setting_key")
    List<ProcSettingPO> selectByProcDefKeyAndType(@Param("procDefKey") String procDefKey,
                                                   @Param("settingType") String settingType);

    /**
     * 根据流程定义Key和设置Key查询
     */
    @Select("SELECT id, proc_def_key, proc_def_name, setting_type, setting_key, setting_value, " +
            "setting_json, status, tenant_id, create_by, create_time, update_by, update_time, " +
            "del_flag, remark FROM fe_wf_setting " +
            "WHERE proc_def_key = #{procDefKey} AND setting_key = #{settingKey} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    ProcSettingPO selectByProcDefKeyAndKey(@Param("procDefKey") String procDefKey,
                                           @Param("settingKey") String settingKey);

    /**
     * 更新设置状态
     */
    @Update("UPDATE fe_wf_setting SET status = #{status}, update_by = #{updateBy}, " +
            "update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") Integer status, @Param("updateBy") String updateBy);
}
