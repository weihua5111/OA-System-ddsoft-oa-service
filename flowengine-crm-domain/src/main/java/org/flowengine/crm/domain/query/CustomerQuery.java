package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 客户列表查询条件。
 * 20261026-chenweihua：查询条件对象放领域层，基础设施与应用层共用同一份定义 ——
 * 两边各写一份必然出现「列表页能筛出来、导出却筛不出来」的口径分叉。
 *
 * <p><b>dateStart/dateEnd 落在 create_time 上</b>：客户维度上唯一有业务含义的时间区间是
 * 「客户是在什么时间段进来的」（契约 §4.6 客户数据分析按新增数统计），不是成立日期；
 * 成立日期是客户的工商属性，用来做区间筛选会和「新增客户数」对不上。
 */
@Data
@Accessors(chain = true)
public class CustomerQuery {

    /** 关键字：命中客户名称或客户编号 */
    private String keyword;

    /**
     * 客户名称模糊查询。
     * 20261123-chenweihua：列表页筛选条最左侧的「客户名称」搜索框专用 ——
     * keyword 是「名称 OR 编号」的联合口径，用户只想按名称搜时命中编号会造成干扰，
     * 因此单独加一个只落在 customer_name 上的条件，与 keyword 可同时生效（AND）。
     */
    private String customerName;

    /** potential / following / active / lost */
    private String status;

    /** visit / phone / online / referral / exhibition / other */
    private String source;

    /** 客户星级 1~5 */
    private Integer level;

    /** enterprise / individual */
    private String customerType;

    /** 归属人；不传则由应用层按数据权限收敛到当前登录人 */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 归属部门 */
    private Long deptId;

    /** 只看公海客户（此时 owner_id 无意义，不做归属收敛） */
    private Boolean isPublic;

    /** 只看重点客户 */
    private Boolean isKey;

    /** 只看保护期客户 */
    private Boolean protectFlag;

    /**
     * 只看垃圾客户池成员。
     *
     * <p>20261103-chenweihua（BP-10）：垃圾客户页按这个标记过滤。
     * 传 true 时不做归属收敛 —— 垃圾池是**共享池**
     * （原型规则：「领取垃圾客户」是客户流入的一条正式路径），
     * 收敛到当前登录人就没人能领走别人的垃圾客户了，口径与公海一致。
     */
    private Boolean isTrash;

    private String industry;

    private String city;

    /** create_time 下界（含），按创建时间过滤 */
    private LocalDate dateStart;

    /** create_time 上界（含），按创建时间过滤 */
    private LocalDate dateEnd;

    /**
     * last_followup_time 下界（含），按**最后跟进时间**过滤。
     *
     * <p>20261026-chenweihua：原型客户列表的主筛选行有一项「最后跟进」，
     * 它筛的是「这段时间内跟进过的客户」——
     * 这跟 dateStart/dateEnd（按创建时间筛「这段时间新进来的客户」）是两件事，
     * 复用同一对字段会让「最近跟进的客户」筛成「最近新建的客户」，结果完全不是用户要的。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastFollowupStart;

    /** last_followup_time 上界（含），按最后跟进时间过滤 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastFollowupEnd;

    /**
     * 排序字段（BP-02）。
     * 传的是「列引用白名单」里的 key，白名单外的字段会被忽略并回落到默认排序。
     */
    private String orderBy;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;
}
