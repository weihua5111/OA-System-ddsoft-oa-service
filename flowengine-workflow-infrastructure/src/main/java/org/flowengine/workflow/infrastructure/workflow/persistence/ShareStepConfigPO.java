package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 共享步骤配置持久化对象 - 对应 fe_share_step_config 表
 */
@Data
@TableName("fe_share_step_config")
public class ShareStepConfigPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户ID */
    @TableField("user_id")
    private Long userId;

    /** 用户名称 */
    @TableField("user_name")
    private String userName;

    /** 流程定义ID */
    @TableField("proc_id")
    private String procId;

    /** 流程名称 */
    @TableField("proc_name")
    private String procName;

    /** 步骤Key */
    @TableField("step_key")
    private String stepKey;

    /** 步骤名称 */
    @TableField("step_name")
    private String stepName;

    /** 步骤配置JSON */
    @TableField("step_config")
    private String stepConfig;

    /** 共享类型: public=公开, private=私有, department=部门内 */
    @TableField("share_type")
    private String shareType;

    /** 来源配置ID */
    @TableField("source_config_id")
    private Long sourceConfigId;

    /** 删除标记 */
    @TableField("del_flag")
    private Integer delFlag;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;
}
