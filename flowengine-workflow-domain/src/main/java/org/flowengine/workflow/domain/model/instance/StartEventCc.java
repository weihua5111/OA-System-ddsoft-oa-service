package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程开始事件抄送配置领域模型（对应 fe_wf_start_event_cc 表）。
 * <p>
 * 字段与 {@code StartEventCcPO} 逐字同名同序，不做任何改名。
 * <p>
 * 与 {@link EndEventCc} 是两张表：前者是流程启动成功后触发的抄送配置，
 * 后者是流程办结（status=3）时触发的抄送配置。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StartEventCc {

    /** 主键 */
    private Long id;

    /** 流程定义ID（proc_id） */
    private String procId;

    /** 被抄送人ID */
    private String ccUserId;

    /** 被抄送人姓名（冗余展示） */
    private String ccUserName;

    /** 操作人 */
    private String operator;

    /** 抄送意见 */
    private String opinion;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}