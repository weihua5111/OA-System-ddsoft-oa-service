package org.flowengine.hr.domain.core.projection;

import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;

/**
 * 部门只读投影行（sys_user 域 sys_dept，人事侧不写部门主数据）。
 * 20261117-chenweihua：B0 部门资源只读 —— 写端点属系统管理域，人事不建第二份部门表。
 * leader 实表是用户 id，负责人姓名经 join sys_user 投影为 leaderName。
 */
@Data
@Accessors(chain = true)
public class HrDeptView implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** sys_dept.dept_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 父部门 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /** 部门名称 */
    private String deptName;

    /** 部门编码 */
    private String deptCode;

    /** 显示排序 */
    private Integer orderNum;

    /** 负责人用户 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long leader;

    /** 负责人姓名（join sys_user.nick_name） */
    private String leaderName;

    /** 状态：0 正常 / 1 停用 */
    private String status;
}