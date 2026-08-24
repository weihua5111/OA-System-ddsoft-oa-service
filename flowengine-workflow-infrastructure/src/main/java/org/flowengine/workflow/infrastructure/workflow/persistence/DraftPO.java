package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程草稿持久化对象 - 对应 fe_wf_draft 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_draft")
public class DraftPO {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 草稿ID（唯一标识）
     */
    @TableField("draft_id")
    private String draftId;

    /**
     * 流程定义Key
     */
    @TableField("proc_key")
    private String procKey;

    /**
     * 流程定义ID
     */
    @TableField("proc_id")
    private String procId;

    /**
     * 流程名称
     */
    @TableField("proc_name")
    private String procName;

    /**
     * 草稿标题
     */
    @TableField("title")
    private String title;

    /**
     * 表单数据（JSON格式）
     */
    @TableField("form_data")
    private String formData;

    /**
     * 发起人
     */
    @TableField("starter")
    private String starter;

    /**
     * 紧急程度
     */
    @TableField("urgency")
    private String urgency;

    /**
     * 业务类型
     */
    @TableField("business_type")
    private String businessType;

    /**
     * 业务Key
     */
    @TableField("business_key")
    private String businessKey;

    /**
     * 扩展数据（JSON格式）
     */
    @TableField("extend_data")
    private String extendData;

    /**
     * 租户ID
     */
    @TableField("tenant_id")
    private Long tenantId;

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
