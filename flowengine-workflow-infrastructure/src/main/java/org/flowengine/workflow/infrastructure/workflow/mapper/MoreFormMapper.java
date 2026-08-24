package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.MoreFormPO;

import java.util.List;

/**
 * 关联表单（MoreForm）数据访问层。
 *
 * 对应旧oa-jees...系统 formdesign 模块的 FormDataMoreFormDao 接口。
 *
 * 主要查询：
 * - 按流程实例ID查询关联表单列表（用于 profile.moreForms）
 * - 按流程定义ID+步骤ID查询关联表单（用于 FormDetail 初始化）
 * - 统计指定流程实例+表单的记录数（用于判断是否已存在关联）
 *
 * [HIGH] Issue#3 Fix: 所有查询方法均支持 limit 参数，防止返回过多数据导致内存溢出。
 *
 * @author 2026-07-22 参照旧后端 srjeeping FormDataMoreFormDao 实现
 */
@Mapper
public interface MoreFormMapper extends BaseMapper<MoreFormPO> {

    /**
     * 按流程实例ID查询关联表单列表（带分页限制）。
     * 用于 profile.moreForms 展示关联表单 tab 列表。
     *
     * [HIGH] Issue#3 Fix: 添加 limit 参数限制返回条数。
     *
     * @param instId 流程实例ID
     * @param limit  返回条数上限（防止数据量过大）
     * @return 关联表单列表（按创建时间倒序）
     */
    @Select("<script>" +
            "SELECT id, inst_id, proc_id, step_id, form_id, form_version, form_name, " +
            "create_user_id, create_user_name, create_time, update_time, del_flag " +
            "FROM fe_wf_more_form " +
            "WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY create_time DESC " +
            "LIMIT #{limit}" +
            "</script>")
    List<MoreFormPO> selectByInstId(@Param("instId") String instId, @Param("limit") int limit);

    /**
     * 按流程定义ID+步骤ID查询关联表单列表（带分页限制）。
     * 用于 FormDetail 组件初始化时获取该步骤的关联表单信息。
     *
     * [HIGH] Issue#3 Fix: 添加 limit 参数限制返回条数。
     *
     * @param procId 流程定义ID
     * @param stepId 步骤定义Key
     * @param limit  返回条数上限（防止数据量过大）
     * @return 关联表单列表
     */
    @Select("<script>" +
            "SELECT id, inst_id, proc_id, step_id, form_id, form_version, form_name, " +
            "create_user_id, create_user_name, create_time, update_time, del_flag " +
            "FROM fe_wf_more_form " +
            "WHERE proc_id = #{procId} AND step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY create_time DESC " +
            "LIMIT #{limit}" +
            "</script>")
    List<MoreFormPO> selectByProcIdAndStepId(@Param("procId") String procId,
                                              @Param("stepId") String stepId,
                                              @Param("limit") int limit);

    /**
     * 按流程实例ID+表单ID+版本号统计记录数。
     * 用于判断该表单是否已在流程实例中关联过。
     *
     * @param instId       流程实例ID
     * @param formId        业务表单ID
     * @param formVersion   业务表单版本
     * @return 记录数量
     */
    @Select("SELECT COUNT(1) FROM fe_wf_more_form " +
            "WHERE inst_id = #{instId} AND form_id = #{formId} AND form_version = #{formVersion} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    int countByInstIdAndFormId(@Param("instId") String instId,
                               @Param("formId") Long formId,
                               @Param("formVersion") Integer formVersion);
}
