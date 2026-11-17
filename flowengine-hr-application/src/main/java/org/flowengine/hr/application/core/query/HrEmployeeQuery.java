package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 员工花名册分页查询条件（投影 sys_user）。
 * 20261117-chenweihua：keyword 对 姓名/账号/工号 模糊；deptId/status 精确；
 * status 是账号状态（0 正常 / 1 停用），员工在离职状态真源即此列。
 */
@Data
@Accessors(chain = true)
public class HrEmployeeQuery {

    /** 关键字：姓名 / 账号 / 工号 模糊 */
    private String keyword;

    /** 主部门 id */
    private Long deptId;

    /** 账号状态：0 正常 / 1 停用 */
    private String status;
}