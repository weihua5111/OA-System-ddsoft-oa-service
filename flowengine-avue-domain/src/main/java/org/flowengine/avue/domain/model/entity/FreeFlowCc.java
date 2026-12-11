package org.flowengine.avue.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自由流抄送实体（表 fe_avue_freeflow_cc）
 * 抄送人只读知会，不参与处理；写本表，绝不写 fe_wf_inst_cc
 * （方案 5.3 红线：自由流与流程引擎零耦合）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_avue_freeflow_cc")
public class FreeFlowCc implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long instId;

    /** 关联触发任务；实例级抄送（apply 时）为 null */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskId;

    private String userId;

    private String userName;

    private Integer readFlag;

    private LocalDateTime createTime;

    private Integer delFlag;

    /** 实例级抄送创建缺省：apply 与转交/退回追加抄送共用（task_id=null 语意"知会"） */
    public static FreeFlowCc initForCreate(Long instId, String userId) {
        return new FreeFlowCc()
            .setInstId(instId).setTaskId(null)
            .setUserId(userId).setReadFlag(0).setDelFlag(0);
    }
}
