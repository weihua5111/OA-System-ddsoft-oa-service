package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 确认记录（双确认 + 结果确认留痕）。
 * 20261007-chenweihua：受约人确认、申请人确认、结果确认三件事共用一张表，
 * 靠 confirm_type 区分。分开建三张表会让「一单的完整确认链」要查三次，
 * 而它们的字段几乎完全一致（谁、何时、结论、意见）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order_confirm")
public class FeRsvOrderConfirm implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    /** provider 受约人确认 / applicant 申请人确认 / result 结果确认 */
    private String confirmType;

    /** accept 同意 / reject 驳回 / modify 改期改人后同意 */
    private String confirmResult;

    private Long operatorId;
    private String opinion;
    private LocalDateTime confirmTime;
}
