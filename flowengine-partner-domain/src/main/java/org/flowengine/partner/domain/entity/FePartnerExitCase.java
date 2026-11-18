package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 退出案件（契约 05 卷 §5.8 专项族 exit，表 fe_partner_exit_case）。
 * 20261116-chenweihua：运行期产生，不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.17 为准
 * （id/exitNo/partnerId/type/reason/status/initiator/initiatedAt/retainStrategy/approver/approvedAt/
 * opinion/startedAt/completedAt/completeNote/cancelledAt/cancelOperator/cancelReason）。
 * 各日期均日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 *
 * <p>draft 草稿 →（submit）checklist 清单核查 →（approve）approved 已批准·待执行 →（start）executing 执行中
 * →（complete）completed 已完成；draft/checklist/approved 可（cancel）cancelled 已取消。
 */
@Data
@Accessors(chain = true)
public class FePartnerExitCase implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 退出编号 EX-年份-完整雪花 */
    private String exitNo;

    /** 退出方伙伴主档 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** exit_type：voluntary/involuntary */
    private String type;

    /** 退出原因 */
    private String reason;

    /** exit_status：draft/checklist/approved/executing/completed/cancelled */
    private String status;

    /** 发起人（审批人不得与之相同） */
    private String initiator;

    /** 发起日期 yyyy-MM-dd（创建落当日） */
    private String initiatedAt;

    /** retain_strategy：archive/blacklist/reactivate */
    private String retainStrategy;

    /** 审批人（审批通过落） */
    private String approver;

    /** 批准日期 yyyy-MM-dd */
    private String approvedAt;

    /** 审批意见 */
    private String opinion;

    /** 启动执行日期 yyyy-MM-dd */
    private String startedAt;

    /** 完成退出日期 yyyy-MM-dd */
    private String completedAt;

    /** 退出完成说明 */
    private String completeNote;

    /** 取消日期 yyyy-MM-dd */
    private String cancelledAt;

    /** 取消操作人 */
    private String cancelOperator;

    /** 取消原因 */
    private String cancelReason;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    @JsonIgnore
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