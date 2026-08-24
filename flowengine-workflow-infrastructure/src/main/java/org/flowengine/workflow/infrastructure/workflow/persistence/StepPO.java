package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 步骤持久化对象 - 对应 fe_wf_step 表
 */
@Data
@TableName("fe_wf_step")
public class StepPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 模型ID - DB 列名为 modelid（驼峰转下划线不会拆开 modelid） */
    @TableField("modelid")
    private String modelid;

    /** 流程ID */
    private String procId;

    /**
     * 步骤ID - DB 列名为 step_id。
     * 显式 @TableField 覆盖默认驼峰转下划线，避免 MP 把字段名原样保留成 stepid。
     */
    @TableField("step_id")
    private String stepid;

    /** 步骤名称 */
    private String name;

    /** 排序号 */
    private Integer ordnum;

    /** 虚拟步骤 - DB 列名为 vstepid */
    @TableField("vstepid")
    private Integer vstepid;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
