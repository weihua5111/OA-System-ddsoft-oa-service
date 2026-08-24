package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程实例步骤持久化对象 - 对应 fe_wf_inst_step 表
 */
@Data
@TableName("fe_wf_inst_step")
public class InstStepPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 步骤实例ID */
    private String stepInstanceId;

    /** 实例ID */
    private String instId;

    /** 流程ID */
    private String procId;

    /** 步骤ID */
    private String stepId;

    /** 步骤名称 */
    private String stepName;

    /** 排序号 */
    private Integer sortNo;

    /** 表单数据JSON - fe_wf_inst_step 表中无此列，由服务层在内存中维护 */
    @TableField(exist = false)
    private String formData;

    /** 接收时间 */
    private LocalDateTime receiveTime;

    /** 处理时间 */
    private LocalDateTime dealTime;

    /** 处理用户 */
    private String dealUser;

    /** Alias for dealUser used by service classes */
    public String getDealUser() {
        return this.dealUser;
    }

    /**
     * 20260522-对齐jiusys：当前办理人字段
     * 对应jiusys oa_inst_step.curhandler 字段
     * 多人用逗号分隔，例如："user1,user2,user3"
     * 注：fe_wf_inst_step 表中无此列，标记为非持久化字段
     */
    @TableField(exist = false)
    private String curhandler;

    /** Delete flag field (used by service compatibility) - fe_wf_inst_step 表中无此列，标记为非持久化字段 */
    @TableField(exist = false)
    private Integer deleteStatus;

    /** Alias for deleteStatus */
    public Integer getDeleteStatus() {
        return this.deleteStatus;
    }

    /** Delete flag: 0-正常, 1-已删除 */
    private Integer delFlag;
}
