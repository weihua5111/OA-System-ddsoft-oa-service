package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程催办领域模型（对应 fe_wf_inst_urge 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：SendMsgApplicationService 从直连 infrastructure
 * InstUrgeMapper/InstUrgePO 改为走 {@code InstUrgeRepository} 端口后，PO 不再出 infrastructure。
 * 字段与 {@code InstUrgePO} 逐字同名同序（含 userIds 逗号串等兼容字段）。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstUrge {

    /** 主键 */
    private Long id;

    /** 实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 步骤名称 */
    private String stepName;

    /** 催办人ID */
    private String fromUserId;

    /** 被催办人ID */
    private String toUserId;

    /** 被催办人ID列表（逗号分隔，兼容 oa-jees… 系统） */
    private String userIds;

    /** 催办消息内容 */
    private String message;

    /** 操作人（兼容） */
    private String operator;

    /** 催办时间 */
    private LocalDateTime urgeTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 任务ID */
    private String taskId;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
