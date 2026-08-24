package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcDefPO;

import java.util.List;

/**
 * 流程定义Mapper接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface ProcDefMapper extends BaseMapper<ProcDefPO> {

    /**
     * 根据流程定义Key查询最新版本
     */
    @Select("SELECT id, proc_def_key, proc_def_name, version, category_id, category_name, description, " +
            "status, model_editor_json, model_svg_xml, form_json, form_type, external_use, " +
            "tenant_id, create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_proc_def WHERE proc_def_key = #{procDefKey} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY version DESC LIMIT 1")
    ProcDefPO selectByProcDefKey(@Param("procDefKey") String procDefKey);

    /**
     * 根据流程定义Key和版本查询
     */
    @Select("SELECT id, proc_def_key, proc_def_name, version, category_id, category_name, description, " +
            "status, model_editor_json, model_svg_xml, form_json, form_type, external_use, " +
            "tenant_id, create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_proc_def WHERE proc_def_key = #{procDefKey} AND version = #{version} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    ProcDefPO selectByProcDefKeyAndVersion(@Param("procDefKey") String procDefKey, @Param("version") Integer version);

    /**
     * 根据分类ID查询流程定义列表
     */
    @Select("SELECT id, proc_def_key, proc_def_name, version, category_id, category_name, description, " +
            "status, model_editor_json, model_svg_xml, form_json, form_type, external_use, " +
            "tenant_id, create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_proc_def WHERE category_id = #{categoryId} " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<ProcDefPO> selectByCategoryId(@Param("categoryId") String categoryId);

    /**
     * 查询所有已发布的流程定义
     */
    @Select("SELECT id, proc_def_key, proc_def_name, version, category_id, category_name, description, " +
            "status, model_editor_json, model_svg_xml, form_json, form_type, external_use, " +
            "tenant_id, create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_proc_def WHERE status = 1 AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY create_time DESC")
    List<ProcDefPO> selectAllPublished();

    /**
     * 更新流程定义状态
     */
    @Update("UPDATE fe_wf_proc_def SET status = #{status}, update_by = #{updateBy}, " +
            "update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") Integer status, @Param("updateBy") String updateBy);

    /**
     * 获取流程定义最大版本号
     */
    @Select("SELECT COALESCE(MAX(version), 0) FROM fe_wf_proc_def " +
            "WHERE proc_def_key = #{procDefKey} AND (del_flag = 0 OR del_flag IS NULL)")
    Integer selectMaxVersion(@Param("procDefKey") String procDefKey);
}
