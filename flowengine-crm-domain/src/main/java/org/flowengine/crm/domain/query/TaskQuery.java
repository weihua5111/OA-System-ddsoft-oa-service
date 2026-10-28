package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * CRM 任务列表查询条件。
 * 20261026-chenweihua：任务按 owner 收敛，ownerId 是数据权限过滤的落点；
 * dateStart / dateEnd 落在 deadline 上 —— 办公域看任务关心的是「这段时间内到期的事」，
 * 落 start_time 上会让「上周到期但没开始」的任务永远查不出来。
 */
@Data
@Accessors(chain = true)
public class TaskQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键字：匹配任务标题 / 编号 */
    private String keyword;

    /** 任务负责人 */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    private Long deptId;

    /** 截止时间区间 */
    private LocalDate dateStart;

    private LocalDate dateEnd;

    /** not_started / doing / cancelled / timeout / finished / unfinished */
    private String status;

    /** normal / followup */
    private String taskType;

    /** 创建人 */
    private Long creatorId;

    /**
     * 关联业务类型（lead / customer / opportunity / order）。
     *
     * 20261026-chenweihua：客户详情、商机详情这些页面的「新建任务」带着业务对象跳过来，
     * 没有这两个筛选位的话，任务列表只能显示全部任务，
     * 用户从客户详情点进去看到的却是一堆不相干的单子。
     */
    private String bizType;

    /** 关联业务主键 */
    private Long bizId;
}
