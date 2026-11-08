package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261107-chenweihua
 * OKR 目标回复持久化对象（fe_okr_objective_reply）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_okr_objective_reply")
public class FeOkrObjectiveReplyPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long objectiveId;

    private String content;

    private String attachJson;

    private String completeStatus;

    private Long relatedObjectiveId;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
