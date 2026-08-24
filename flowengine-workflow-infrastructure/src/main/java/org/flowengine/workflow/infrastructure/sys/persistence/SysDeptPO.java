package org.flowengine.workflow.infrastructure.sys.persistence;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 与 RuoYi sys_dept 对齐的最小字段，供兼容层查询部门信息。
 *
 * <p>20260806-Bug-fix：扩展字段包含部门副负责人 (deputy_leader) 和 部门文员 (clerk)。
 * <p>字段在生产库已通过 {@code ALTER TABLE sys_dept ADD COLUMN ...} 加列；
 * 原 VO 反射读取失败（SysDeptVo 未映射），导致 {@code deptDeputy} / {@code deptClerk}
 * 运行时永远解析为空。修复：
 * <ul>
 *   <li>PO 加两字段（deputyLeader / clerk），让 MyBatis 自动映射</li>
 *   <li>Facade Adapter 用此 PO 走原生 SQL，绕过 VO 字段缺失问题</li>
 * </ul>
 */
@Data
@TableName("sys_dept")
public class SysDeptPO {

    @TableId("dept_id")
    private Long deptId;

    private Long parentId;

    private String deptName;

    /** 部门负责人用户ID */
    private Long leader;

    /**
     * 部门副负责人用户ID —— 20260806 新增。
     */
    @TableField("deputy_leader")
    private Long deputyLeader;

    /**
     * 部门文员（办事员）用户ID —— 20260806 新增。
     */
    @TableField("clerk")
    private Long clerk;

    private String status;

    private String delFlag;
}

