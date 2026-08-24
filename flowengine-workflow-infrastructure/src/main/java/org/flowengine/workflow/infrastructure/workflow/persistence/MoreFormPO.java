package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 关联表单（MoreForm）持久化对象。
 *
 * 对应旧oa-jees...系统 formdesign 模块的 FormDataMoreForm 表。
 * 用于记录流程实例关联的多个业务表单（关联表单）元数据。
 *
 * 主要用途：
 * - 存储流程实例与业务表单的关联关系
 * - 支持 profile.moreForms 展示关联表单 tab 列表
 * - 支持关联表单详情查看（通过 FormDetail 组件）
 *
 * 表名：fe_wf_more_form（RuoYi V5 统一前缀）
 *
 * @author 2026-07-22 参照旧后端 srjeeping/formdesign FormDataMoreForm 实现
 */
@Data
@TableName("fe_wf_more_form")
public class MoreFormPO {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 流程实例ID（主业务键，用于关联当前运行的流程实例）
     * 对应旧系统：FormDataMoreForm.flowInstId
     */
    @TableField("inst_id")
    private String instId;

    /**
     * 流程定义ID（模型标识）
     * 对应旧系统：FormDataMoreForm.flowId
     */
    @TableField("proc_id")
    private String procId;

    /**
     * 步骤定义Key（Flowable taskDefinitionKey）
     * 对应旧系统：FormDataMoreForm.flowStepId
     */
    @TableField("step_id")
    private String stepId;

    /**
     * 业务表单ID（来自表单设计器的 formId）
     * 对应旧系统：FormDataMoreForm.formId
     */
    @TableField("form_id")
    private Long formId;

    /**
     * 业务表单版本号
     * 对应旧系统：FormDataMoreForm.formVersion
     */
    @TableField("form_version")
    private Integer formVersion;

    /**
     * 业务表单名称（用于 Tab 显示）
     * 对应旧系统：FormDataMoreForm.formName
     */
    @TableField("form_name")
    private String formName;

    /**
     * 创建人ID
     */
    @TableField("create_user_id")
    private Long createUserId;

    /**
     * 创建人登录名
     */
    @TableField("create_user_name")
    private String createUserName;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /**
     * 删除标志: 0-正常, 1-已删除
     */
    @TableField("del_flag")
    private Integer delFlag;
}
