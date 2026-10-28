package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * CRM 日程列表查询条件。
 * 20261026-chenweihua：日期区间落在 start_time 上 ——
 * 日历视图是按「某一天有哪些日程」定位的，落 end_time 上会让跨天日程在日历里漏格。
 */
@Data
@Accessors(chain = true)
public class ScheduleQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键字：匹配日程标题 */
    private String keyword;

    /** 日程归属人 */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    private Long deptId;

    /** 开始时间区间 */
    private LocalDate dateStart;

    private LocalDate dateEnd;

    /** not_started / doing / timeout / finished / cancelled */
    private String status;

    /** 创建人 */
    private Long creatorId;
}
