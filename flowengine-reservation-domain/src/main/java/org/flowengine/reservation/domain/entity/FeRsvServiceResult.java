package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 服务结果（用户点名的履约三表之一）。
 * 20261007-chenweihua：回答「服务做成了什么样」——结论、交付物、费用、验收状态。
 * result_detail 的结构随服务类型变化（维修是配件清单、门诊是处方、巡检是项点表），
 * 故存 jsonb 而不是给每类服务建子表：加一类服务不该动表结构。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_service_result")
public class FeRsvServiceResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    /** completed 已解决 / partial 部分解决 / unsolved 未解决 / transferred 已转派 / delayed 需延期 */
    private String resultType;

    private String resultSummary;

    /** 结构化结果（配件清单/费用明细/巡检项点），随服务类型而定 */
    private String resultDetail;

    private BigDecimal costAmount;
    private Integer durationMinutes;
    private Integer attachmentCount;

    private String signRequired;
    private String signName;
    private LocalDateTime signTime;

    private Long confirmBy;
    private LocalDateTime confirmTime;

    /** pending 待确认 / confirmed 已确认 / rejected 已驳回 */
    private String confirmStatus;

    private String rejectReason;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
