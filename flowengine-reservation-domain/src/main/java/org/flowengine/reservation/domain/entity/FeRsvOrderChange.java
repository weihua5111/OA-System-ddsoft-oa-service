package org.flowengine.reservation.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 变更记录（改约 / 取消 / 改派 / 重开）。
 * 20261007-chenweihua：与轨迹表的分工是「轨迹记状态变化，本表记内容变化」。
 * 改约前后时间、改派前后受约人这些字段轨迹表装不下，
 * 而它们恰恰是库存释放与重占的审计依据——「这一格为什么被占了两次」只能靠本表回答。
 */
@Data
@Accessors(chain = true)
public class FeRsvOrderChange implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long orderId;

    /** reschedule 改约 / cancel 取消 / transfer 改派 / reopen 重开 */
    private String changeType;

    private LocalDateTime oldStartTime;
    private LocalDateTime oldEndTime;
    private LocalDateTime newStartTime;
    private LocalDateTime newEndTime;

    private Long oldProviderId;
    private Long newProviderId;

    private String reason;
    private Long operatorId;
    private String operatorRole;
}
