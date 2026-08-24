package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 书签持久化对象 - 对应 fe_workflow_bookmark 表
 */
@Data
@TableName("fe_workflow_bookmark")
public class WorkflowBookmarkPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程实例ID */
    @TableField("inst_id")
    private String instId;

    /** 流程定义ID */
    @TableField("proc_id")
    private String procId;

    /** 用户ID */
    @TableField("user_id")
    private Long userId;

    /** 书签名称 */
    @TableField("bookmark_name")
    private String bookmarkName;

    /** 书签URL */
    @TableField("bookmark_url")
    private String bookmarkUrl;

    /** 书签类型: FLOW/PROCESS/FORM */
    @TableField("bookmark_type")
    private String bookmarkType;

    /** 描述 */
    @TableField("description")
    private String description;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;
}
