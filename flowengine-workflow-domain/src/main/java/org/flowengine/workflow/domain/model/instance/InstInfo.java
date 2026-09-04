package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程实例信息领域模型（对应 fe_wf_inst_info 表只读子集）
 * <p>
 * 仅包含分类统计场景所需的字段，后续阶段扩展实例管理时再补全。
 *
 * @author Devin
 * @date 2026-09-04
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InstInfo {

    /** 主键 */
    private Long id;

    /** 实例 ID */
    private String instId;

    /** 流程名称 */
    private String name;

    /** 流水号 */
    private String sn;

    /** 发起人 */
    private String starter;

    /** 实例状态: 1-申请, 2-执行中, 3-已办结 */
    private Integer status;

    /** 删除状态: 0-未删除, 1-已删除 */
    private Integer deleteStatus;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 流程定义 ID */
    private String procId;

    /** 流程键 */
    private String procKey;

    /** 创建时间 */
    private LocalDateTime createTime;
}
