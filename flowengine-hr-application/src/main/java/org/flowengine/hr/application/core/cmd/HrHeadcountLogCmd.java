package org.flowengine.hr.application.core.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 编制调整流水追加入参（只增不改不删，hr_headcount_log）。
 * 20261117-chenweihua：operator 由服务端取登录人展示名，不接受客户端入参；
 * 部门/岗位/年度冗余携带，编制删除后仍可追溯。
 */
@Data
public class HrHeadcountLogCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 所属编制 hr_headcount.id（编制已删除时可空） */
    private Long headcountId;

    /** 部门（冗余） */
    private Long deptId;

    /** 岗位（冗余） */
    private Long postId;

    /** 编制年度（冗余） */
    private Integer year;

    /** 调整前人数（必填） */
    private Integer beforeCount;

    /** 调整后人数（必填） */
    private Integer afterCount;

    /** 调整原因 */
    private String reason;

    /** 备注 */
    private String remark;
}