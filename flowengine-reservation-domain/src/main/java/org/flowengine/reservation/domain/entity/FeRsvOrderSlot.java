package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 预约单占用时段。
 * 20261007-chenweihua：一单可占多个时段（跨时段会议、连续课程、周期子单），
 * 所以占用关系必须独立成表而不是在 fe_rsv_order 上加一个 slot_id 了事——
 * 后者在取消时只能释放一个时段，多时段单会漏释放，表现为「取消了名额却没放出来」。
 *
 * <p>本表同时是释放库存的依据：取消与改约都按本表的 slot_id 逐条归还。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order_slot")
public class FeRsvOrderSlot implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;
    private Long slotId;
    private Long resourceId;
    private LocalDate slotDate;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    /** 该时段上本单占用的份数 */
    private Integer quantity;
}
