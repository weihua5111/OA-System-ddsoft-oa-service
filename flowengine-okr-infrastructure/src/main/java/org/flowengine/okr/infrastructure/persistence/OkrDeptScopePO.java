package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 部门树的持久化投影（只取数据权限与部门名展示需要的四列）。
 *
 * <p>20261010-chenweihua：OKR 的数据权限要算「本部门及下级」，
 * 本类直接映射系统既有的 sys_dept，<b>不新建部门表、也不复制一份部门数据</b>——见方案 §4 M10
 * 「自建 sys_dept 数据权限」即指自建这套过滤逻辑，而非自建部门表。
 * 复制一份就意味着两边要同步，而部门调整是常态，
 * 不同步会出现「离职人员的部门还能被看到」。
 *
 * <p>20261106-chenweihua：补 {@code dept_name}。团队下拉原先用「部门 + id」占位名，
 * 界面显示的不是配置口径而是自造文案；名称只能来自 sys_dept 本身。
 *
 * <p>字段按 <b>DB 实测</b>对齐（F10 教训）：{@code dept_id/parent_id bigint}、
 * {@code dept_name/ancestors/del_flag varchar/char}。与 reservation 的 SysDeptScopePO 取值一致，
 * 但刻意各自持有——两个业务域共享一个 PO 会让任何一个域的表结构变动牵连另一个。
 */
@Data
@TableName("sys_dept")
public class OkrDeptScopePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long deptId;

    private Long parentId;

    /** 部门名称，sys_dept 为唯一事实源 */
    private String deptName;

    /** 祖级列表，形如 {@code 0,100,101} */
    private String ancestors;

    private String delFlag;
}
