package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 业绩目标查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用；
 * 放在应用层会让基础设施层反向依赖应用层。
 *
 * <p>keyword / ownerId / deptId / dateStart / dateEnd 是全模块统一筛选位，
 * 各实体只在此基础上追加自己的业务筛选列。
 *
 * <p>dateStart / dateEnd 落在创建时间上：目标表没有业务日期列，
 * 目标覆盖的年月已由 year / month / quarter 三个筛选位表达，
 * 日期区间只能退到创建时间上，否则这两个筛选位无处安放。
 */
@Data
@Accessors(chain = true)
public class TargetQuery {

    /** 关键字：匹配目标编号 / 目标名称 */
    private String keyword;

    /** 归属人；为空时由应用层按当前登录人收敛 */
    private Long ownerId;

    /** 归属部门 */
    private Long deptId;

    /** 创建时间起（含） */
    private LocalDate dateStart;

    /** 创建时间止（含） */
    private LocalDate dateEnd;

    /**
     * 目标范围：member / dept / company（业务口径）。
     *
     * <p>20261026-chenweihua：这里原先挤着两个不同义的东西 —— 「目标范围」与数据权限的
     * 「数据范围」同名同字段，前端传 scope=all 想看全量，仓储却拿它去等值匹配库里的
     * scope 列（member/dept/company），结果一条都查不出来而且不报错，所以拆成 targetScope。
     * 20261106-chenweihua：数据范围那个 scope 字段本身删掉 —— 业绩目标本来就是
     * 部门/公司级视图，契约 §2.2 把它列在不收敛清单里，留着一个没人读的字段只会让人以为能传。
     * 按负责人看目标走 ownerId。
     */
    private String targetScope;

    /** 指标：amount / customer / opportunity / followup */
    private String metric;

    /** 目标周期：month / quarter / year */
    private String period;

    /** 目标年份 */
    private Integer year;

    /** 目标月份 */
    private Integer month;

    /** 目标季度 */
    private Integer quarter;

    /**
     * 数据权限内部标记：按登录人收敛时是否同时放出部门/公司级目标。
     * 20261026-chenweihua：部门/公司目标的归属人存的是该部门或公司的代表 id 而不是某个人的 id，
     * 一律按「归属人 = 当前用户」过滤会把所有部门/公司目标对所有人隐藏，
     * 所以成员目标按人收敛、部门和公司级目标不过滤（契约 §3 的口径）。
     */
    private Boolean includeSharedScope;
}
