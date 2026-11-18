package org.flowengine.hr.application.core.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 编制新增/修改入参（前端 HrHeadcount，core.ts）。
 * 20261117-chenweihua：同 (deptId,postId,year) 重复校验在创建时执行；
 * 修改只允许改 count/reason/remark —— 部门×岗位×年度是编制身份，不可迁移。
 */
@Data
public class HrHeadcountCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 部门 sys_dept.dept_id（创建必填，不可修改） */
    private Long deptId;

    /** 岗位 sys_post.post_id（创建必填，不可修改） */
    private Long postId;

    /** 编制年度（创建必填，不可修改） */
    private Integer year;

    /** 编制人数（必填，非负） */
    private Integer count;

    /** 编制说明/调整原因 */
    private String reason;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}