package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程实例步骤领域模型（对应 fe_wf_inst_step 表，全字段）。
 *
 * <p>20261014-A0-2 第 6 批新增：ProcessMonitorDataService.getTimeline 与
 * ProcessMonitorApplicationService.getInstStepDealInfo 从直连 infrastructure
 * InstStepMapper/InstStepPO 改为走 {@code InstStepQueryRepository} 端口后，PO 不再出 infrastructure。
 *
 * <p><b>为什么必须全字段</b>：{@code getInstStepDealInfo} 把整份步骤列表原样塞进
 * {@code result.put("steps", steps)}，由 Controller 直接序列化给前端，
 * 因此 {@code curhandler / formData / deleteStatus} 这三个 {@code @TableField(exist = false)}
 * 的内存字段也在 JSON 契约内，缺一个就静默丢字段。
 *
 * <p>字段与 {@code InstStepPO} 逐字同名同序；PO 上那两个手写的
 * {@code getDealUser()} / {@code getDeleteStatus()} 别名 getter 只是 Lombok {@code @Data}
 * 对同名字段生成 getter 的重复声明（不是额外字段），故领域模型侧不需要额外补访问器。
 *
 * <p>与 {@link InstStepBrief}（当前待办摘要三字段）、{@link InstStepDetail}（时间线展示子集）
 * 的关系：本类是全字段版本，用于需要把整行原样交给前端的场景。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstStep {

    /** 主键 */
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

    /** 表单数据JSON（内存字段，表中无此列） */
    private String formData;

    /** 接收时间 */
    private LocalDateTime receiveTime;

    /** 处理时间 */
    private LocalDateTime dealTime;

    /** 处理用户 */
    private String dealUser;

    /** 当前办理人，多人用逗号分隔（内存字段，表中无此列） */
    private String curhandler;

    /** 删除状态（内存字段，表中无此列） */
    private Integer deleteStatus;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
