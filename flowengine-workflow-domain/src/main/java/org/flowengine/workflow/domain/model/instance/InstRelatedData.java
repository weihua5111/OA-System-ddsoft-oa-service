package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程实例相关数据领域模型（对应 fe_wf_inst_related_data 表）
 * <p>
 * 兼容旧oa-jees...系统 com.huarui.flowsvc.model.InstRelatedData。
 * 字段与 {@code InstRelatedDataPO} 逐字同名同序，不做任何改名。
 * 与 {@link WorkflowRelatedData} 不是同一张表（后者对应 fe_workflow_related_data），二者不可合并。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstRelatedData {

    /** 主键 */
    private String id;

    /** 流程实例ID */
    private String instId;

    /** 流程步骤ID */
    private String stepId;

    /** 选择器数据ID */
    private String dateId;

    /** 登录账号 */
    private String loginName;

    /** 用户名称 */
    private String userName;

    /** 模块名称 */
    private String moduleName;

    /** 数据内容 */
    private String dataContent;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 排序号 */
    private Integer sortNo;

    /** 是否可删除 */
    private Boolean isDelete;
}
