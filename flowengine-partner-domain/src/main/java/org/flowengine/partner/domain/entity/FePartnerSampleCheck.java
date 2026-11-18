package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 样品验证（契约 02 卷 §2.5 / 附录 A.57、A.100.13，真源 demo/sample.ts SampleCheck）。
 *
 * <p>送检→启动验收→出结论（合格/不合格）→可取消；不合格可重新送检（round+1，prevId 留痕）。
 * 验收人≠送检人（不相容职务分离）、结论必须附报告、不合格必须写原因，口径在应用服务。
 * 独立 owner 档，owner/dept 用于 mine/dept/all 范围收敛。</p>
 */
@Data
@Accessors(chain = true)
public class FePartnerSampleCheck implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /** 送检单号 SP-2026-序号 */
    private String sampleNo;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;
    /** 样品名称 */
    private String name;
    /** 类别：material/component/finished/package */
    private String category;
    /** 规格型号 */
    private String spec;
    /** 送检数量（须≥1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal quantity;
    /** 工艺说明（材质/工艺路线/关键参数） */
    private String processNote;
    /** 送检人姓名 */
    private String submittedBy;
    /** 送检日期 yyyy-MM-dd */
    private String submittedAt;
    /** 送检轮次：首次 1，不合格重新送检 +1 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer round;
    /** 上一轮记录 id（重新送检留痕） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long prevId;
    /** 状态：submitted/testing/passed/failed/cancelled */
    private String status;
    /** 验收人姓名（不得与送检人相同） */
    private String inspector;
    /** 启动验收日期 yyyy-MM-dd */
    private String startedAt;
    /** 出结论日期 yyyy-MM-dd */
    private String concludedAt;
    /** 验收报告附件（演示层文件名占位，后端接 OSS） */
    private String reportUrl;
    /** 不合格原因（不合格必填） */
    private String failReason;
    /** 验证评分 0-100（选填） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal score;
    /** 验收备注 */
    private String note;
    /** 取消操作人姓名 */
    private String cancelOperator;
    /** 取消日期 yyyy-MM-dd */
    private String cancelledAt;
    /** 取消原因 */
    private String cancelReason;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;
    private String ownerName;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;
    private String deptName;
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;
    private String remark;

    @JsonIgnore
    private String delFlag;
    @JsonIgnore
    private String tenantId;
    @JsonIgnore
    private String createBy;
    @JsonIgnore
    private LocalDateTime createTime;
    @JsonIgnore
    private String updateBy;
    @JsonIgnore
    private LocalDateTime updateTime;
}