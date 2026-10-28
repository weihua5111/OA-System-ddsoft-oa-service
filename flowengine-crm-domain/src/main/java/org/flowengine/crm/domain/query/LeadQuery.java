package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 销售线索列表查询条件。
 * 20261026-chenweihua：筛选项取自契约 §4.2（status/source/level/ownerId/isPublic）。
 *
 * <p>dateStart/dateEnd 落在 create_time 上，与客户域保持同一口径：
 * 「某段时间新增了多少线索」是线索列表最常问的问题。
 */
@Data
@Accessors(chain = true)
public class LeadQuery {

    /** 关键字：命中线索名称或线索编号 */
    private String keyword;

    /** new / following / converted / invalid */
    private String status;

    /** visit / phone / online / referral / exhibition / other */
    private String source;

    /** 线索星级 1~5 */
    private Integer level;

    /** 归属人；不传则由应用层按数据权限收敛到当前登录人 */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 归属部门 */
    private Long deptId;

    /** 1 只看公共线索（此时 owner_id 无意义，不做归属收敛） */
    private Boolean isPublic;

    /** create_time 下界（含） */
    private LocalDate dateStart;

    /** create_time 上界（含） */
    private LocalDate dateEnd;

    /**
     * last_followup_time 下界（含），按**最后跟进时间**过滤。
     *
     * <p>20261026-chenweihua：原型的线索列表主筛选行有一项「最后跟进」，
     * 它筛的是「这段时间内跟进过的线索」——
     * 与 dateStart/dateEnd（按创建时间筛新增线索）是两件事，混用会把结果筛反。
     */
    private LocalDateTime lastFollowupStart;

    /** last_followup_time 上界（含），按最后跟进时间过滤 */
    private LocalDateTime lastFollowupEnd;
}
