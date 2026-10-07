package org.flowengine.reservation.infrastructure.po;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 时段库存的持久化投影（只读 fe_rsv_slot 的库存相关列）。
 * 20261007-chenweihua：本类刻意放在 infrastructure 的 po 包而不是 domain 的 entity 包，
 * 也不叫 FeRsvSlot——配置域（P2）一定会建自己的 FeRsvSlot 实体与仓储，
 * 若这里再建一个同名领域实体，两侧类冲突不说，还会出现「运行域以为自己拥有这张表」的错觉。
 *
 * <p>本类只是运行域在配置域库存端口就绪前<b>临时直读</b>用的投影，
 * 只声明库存扣减必需的列，不承担任何领域语义。A2 的 SlotInventoryService 一旦上线，
 * 本类与对应 Mapper 一并删除。
 */
@Data
@TableName("fe_rsv_slot")
public class RsvSlotStockPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long serviceId;
    private Long resourceId;
    private LocalDate slotDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer capacity;
    private Integer bookedCount;
    private Integer lockedCount;
    private Integer version;
    private String status;
    private String delFlag;
}
