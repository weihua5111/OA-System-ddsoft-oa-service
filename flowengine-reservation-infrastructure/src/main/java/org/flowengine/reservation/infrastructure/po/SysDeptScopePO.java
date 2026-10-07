package org.flowengine.reservation.infrastructure.po;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 部门树的持久化投影（只取数据权限需要的三列）。
 * 20261007-chenweihua：P3-20 的 DEPT 模式要算「本部门及下级」，
 * 本类直接映射系统既有的 sys_dept，不新建部门表、也不复制一份部门数据——
 * 复制一份就意味着两边要同步，而部门调整是常态，不同步会出现「离职人员的部门还能被看到」。
 *
 * <p>放在 infrastructure 的 po 包是因为它只是查询用的投影，
 * 不是预约域的领域概念，不进 domain.entity。
 */
@Data
@TableName("sys_dept")
public class SysDeptScopePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long deptId;
    private Long parentId;

    /** 祖级列表，形如 {@code 0,100,101} */
    private String ancestors;
    private String delFlag;

    /**
     * 部门名称。
     * 20261007-chenweihua：只读，供订单详情回填「申请人部门名」。
     * 加这一列是为了让详情页不必显示一个空白的部门栏——订单上只存了 dept_id。
     */
    private String deptName;
}
