package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 入职单列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：name 模糊；status 映射实体 approvalStatus 列。
 */
@Data
@Accessors(chain = true)
public class HrOnboardingQuery {

    /** 候选人 id */
    private Long candidateId;

    /** 候选人姓名（模糊） */
    private String name;

    /** 联系电话（精确） */
    private String phone;

    /** 拟入职部门 id */
    private Long deptId;

    /** 拟入职岗位 id */
    private Long postId;

    /** 拟定职级 id */
    private Long levelId;

    /** 工号（精确） */
    private String employeeNo;

    /** 单据状态（映射 approval_status） */
    private String status;
}