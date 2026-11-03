package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 工作报告。
 * 20261026-chenweihua：日报 / 周报 / 月报的唯一区别是「覆盖周期」，
 * 所以周期落在 period_start / period_end 两个日期上，而不是靠提交时间去猜。
 *
 * <p>submitter_id 是报告的归属人（提交人），工位上等同于 owner；
 * 主管看下属报告走 dept_id 过滤，列表不按部门强收敛。
 *
 * <p>本实体是纯 POJO，不带任何 MyBatis 注解；表映射在 infrastructure 侧的 PO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmWorkReport implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花 ID 超过 JS 安全整数，必须以字符串出参 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 报告编号 */
    private String reportNo;

    /** daily 日报 / weekly 周报 / monthly 月报 */
    private String reportType;

    /** 报告标题 */
    private String title;

    /** 报告正文 */
    private String content;

    /** 工作总结 */
    private String workSummary;

    /** 下阶段计划 */
    private String workPlan;

    /** 提交人 */
    private Long submitterId;

    private String submitterName;

    private Long deptId;

    /**
     * 接收人 id。
     *
     * <p>20261031-chenweihua（BP-13）：原型《报告统计》有「提交给我的」这一档，
     * 要按「这份报告是提交给我的」过滤，就得有「接收人」这一列 ——
     * 只有提交人、没有接收人，这一档永远查不出东西。
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recipientId;

    /** 接收人姓名（冗余列，列表页直接读） */
    private String recipientName;

    /** 提交时间 */
    private LocalDateTime submitTime;

    /** 报告周期起 */
    private LocalDate periodStart;

    /** 报告周期止 */
    private LocalDate periodEnd;

    /** submitted 已提交 / read 已阅 */
    private String status;

    private String remark;

    private String delFlag;

    private String tenantId;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
