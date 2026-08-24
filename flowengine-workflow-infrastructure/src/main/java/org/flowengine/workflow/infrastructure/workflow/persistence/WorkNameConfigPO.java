package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 工作名称表达式配置持久化对象
 * 用于存储工作名称表达式和自动编号配置
 */
@Data
@TableName("fe_wf_work_name_config")
public class WorkNameConfigPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程ID */
    @TableField("proc_id")
    private String procId;

    /** 自动编号起始值 */
    @TableField("auto_begin_number")
    private Integer autoBeginNumber;

    /** 自动编号长度 */
    @TableField("auto_number_length")
    private Integer autoNumberLength;

    /** 工作名称表达式 */
    @TableField("work_name_expression")
    private String workNameExpression;

    /** 当前最大编号 */
    @TableField("max_number")
    private Integer maxNumber;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;
}
