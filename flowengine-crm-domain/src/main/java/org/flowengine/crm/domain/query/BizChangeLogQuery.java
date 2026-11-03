package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 业务变更流水查询条件。
 *
 * <p>20261030-chenweihua（BP-09）：客户详情的「归属记录」页签要按日期范围查历史，
 * 「操作日志」页签要按业务对象倒序取 —— 两个页签共用这一份查询口径。
 */
@Data
@Accessors(chain = true)
public class BizChangeLogQuery {

    /** 业务对象类型：customer / lead / contact / opportunity / order */
    private String bizType;

    /** 业务对象主键 */
    private Long bizId;

    /** 变更类型 */
    private String changeType;

    /** 变更时间下界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime timeStart;

    /** 变更时间上界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime timeEnd;

    /** 关键字：命中业务对象名称 / 变更字段 / 原因 */
    private String keyword;
}
