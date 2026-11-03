package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 客户归属变更流水查询条件。
 *
 * <p>20261103-chenweihua（BP-10）：客户详情的「归属记录」页签按客户 + 日期范围查历史。
 *
 * <p>日期参数走 {@code yyyy-MM-dd HH:mm:ss}：
 * 归属记录的操作时间是**带时刻**的时间戳（同一分钟内可能写了两条），
 * 只传日期会把当天的记录按 00:00:00 截断。
 */
@Data
@Accessors(chain = true)
public class CustomerOwnershipQuery {

    /** 客户主键 */
    private Long customerId;

    /** 操作时间下界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime timeStart;

    /** 操作时间上界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime timeEnd;

    /** 操作方式：create / claim / transfer / to_public / trash / restore / merge */
    private String actionType;
}
