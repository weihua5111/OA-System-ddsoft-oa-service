package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;

/**
 * 综合数据统计出参。
 * 20261026-chenweihua：字段名与前端 src/types/api/crms.ts 的 CrmSummaryVO 逐字段对齐。
 *
 * <p><b>attendanceCount</b>：事实源在宿主 attendance 模块的打卡记录表
 * （CRM 域不重复建考勤表 —— 造第二份同义表就是造第二个事实源）。
 * BP-05 收尾前它恒为 null，因为当时 CRM 域里确实没有任何考勤数据源；
 * 现在口径已接通，值是真实打卡条数：查过没有记录就是 0（真事实），
 * 不再是「查不出所以给 null」。保留 {@code Integer} 而不是改 int，
 * 是为了让「源不可用」这种情形仍能表达成 null（前端显示「—」）而不是假 0。
 */
@Data
@Schema(description = "综合数据统计")
public class CrmSummaryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 审批单总数 */
    @Schema(description = "审批单总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer approvalCount;

    /** 任务总数 */
    @Schema(description = "任务总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer taskCount;

    /** 工作报告总数 */
    @Schema(description = "工作报告总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer workReportCount;

    /** 考勤数：打卡记录总数（事实源：宿主 attendance_checkin_record） */
    @Schema(description = "考勤数（打卡记录总数）")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer attendanceCount;

    /** 工单总数 */
    @Schema(description = "工单总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer workOrderCount;

    /** 短信群发已发送条数 */
    @Schema(description = "短信已发送条数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer smsSentCount;

    /** 邮件群发已发送条数 */
    @Schema(description = "邮件已发送条数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer emailSentCount;

    /** 通话记录总数 */
    @Schema(description = "通话记录总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer callCount;
}
