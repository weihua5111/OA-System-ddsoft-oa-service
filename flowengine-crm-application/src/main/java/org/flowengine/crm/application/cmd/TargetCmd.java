package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 业绩目标命令对象。
 * 20261026-chenweihua：只承载业务列，审计列（createBy/createTime/updateBy/updateTime/
 * delFlag/tenantId/version）由服务端维护，前端提交一律忽略。
 *
 * <p><b>已达成两列不接受前端传值</b>：达成情况由统计口径按目标周期回算后回填，
 * 新增目标时随手填一个达成值，完成率从入库起就是假的；修改时覆盖更是会把真实进度抹掉。
 */
@Data
public class TargetCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 目标编号，留空由服务端按雪花 id 生成 */
    private String targetNo;

    /** 目标名称 */
    private String targetName;

    /** 目标范围：member 成员目标 / dept 部门目标 / company 公司目标 */
    private String scope;

    /** 指标：amount 成交金额 / customer 新增客户 / opportunity 新增商机 / followup 跟进次数 */
    private String metric;

    /** 目标金额（指标为成交金额时有效） */
    private BigDecimal targetAmount;

    /** 目标数量（指标为新增客户/新增商机/跟进次数时有效） */
    private Integer targetCount;

    /** 已达成金额（服务端忽略前端传值，由统计口径回填） */
    private BigDecimal achievedAmount;

    /** 已达成数量（服务端忽略前端传值，由统计口径回填） */
    private Integer achievedCount;

    /** 目标周期：month 月 / quarter 季 / year 年 */
    private String period;

    /** 目标年份 */
    private Integer year;

    /** 目标月份（周期为月时有效，其余必须为 0） */
    private Integer month;

    /** 目标季度（周期为季时有效，其余必须为 0） */
    private Integer quarter;

    /** 归属人 id：范围为成员时是成员本人，范围为部门/公司时是该部门或公司的代表 id */
    private Long ownerId;

    /** 归属人姓名 */
    private String ownerName;

    /** 归属部门 */
    private Long deptId;

    /** 备注 */
    private String remark;
}
