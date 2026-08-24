package org.flowengine.domain.readmodel.dept;

import lombok.Data;

import java.util.List;

/**
 * 部门查询条件
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
public class DeptQueryCondition {

    /** 部门ID */
    private Long deptId;

    /** 部门ID列表 */
    private List<Long> deptIds;

    /** 父部门ID */
    private Long parentId;

    /** 部门名称 */
    private String deptName;

    /** 部门类型 */
    private String deptCategory;

    /** 部门状态 */
    private String status;

    /** 部门状态列表 */
    private List<String> statuses;

    /** 租户ID */
    private Long tenantId;

    /** 负责人 */
    private Long leader;

    /** 负责人名称 */
    private String leaderName;

    /** 关键词 */
    private String keyword;

    /** 排序字段 */
    private String orderBy;

    /** 排序方向 */
    private String sortDirection;
}
