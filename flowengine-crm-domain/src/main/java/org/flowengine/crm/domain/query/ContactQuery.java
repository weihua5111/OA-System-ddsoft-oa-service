package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 联系人列表查询条件。
 * 20261026-chenweihua：筛选项取自契约 §4.2（customerId/ownerId/isKey）。
 *
 * <p><b>customerId 是联系人列表的主入口</b>：客户详情页要展示该客户下的全部联系人，
 * 这是联系人最常见的查询路径。
 *
 * <p><b>20261101-chenweihua（BP-08）补齐原型筛选栏的其余筛选项</b>：
 * 原型《联系人列表》的主筛选行是「关键词 / 最后跟进 / 联系人生日 / 角色 / 最后联系」，
 * 高级搜索是「联系人分类 / 归属人员 / 创建时间」。
 * 此前前端把这些参数都发过来了，但 Query 里没有对应字段 ——
 * Spring 绑定不上就**静默忽略**，用户点了筛选看着像「没反应」。
 * 补齐后：角色 → role、生日 → birthdayStart/End、最后联系 → lastContactStart/End、
 * 最后跟进 → lastFollowupStart/End（筛的是**所属客户**的最后跟进时间）。
 *
 * <p><b>日期参数的时间格式</b>：前端统一发 {@code yyyy-MM-dd HH:mm:ss}
 * （见 oa-web 的 date-range.ts），而 Spring 默认只用 ISO 解析 LocalDateTime（要带 T），
 * 不加 {@code @DateTimeFormat} 的字段一收到就是 500。
 */
@Data
@Accessors(chain = true)
public class ContactQuery {

    /** 关键字：命中联系人姓名或手机号 */
    private String keyword;

    /** 所属客户主键 */
    private Long customerId;

    /** 归属人；不传则由应用层按数据权限收敛到当前登录人 */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 归属部门 */
    private Long deptId;

    /** 1 只看关键联系人 */
    private Boolean isKey;

    /**
     * 角色（原型筛选栏的「角色」下拉）。
     * 取值见前端 CRM_CONTACT_ROLE_OPTIONS（决策人 / 联系人 / 关键人 等）。
     */
    private String role;

    /** 生日下界（含） */
    private LocalDate birthdayStart;

    /** 生日上界（含） */
    private LocalDate birthdayEnd;

    /** 最后联系时间下界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastContactStart;

    /** 最后联系时间上界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastContactEnd;

    /**
     * 所属客户最后跟进时间下界（含）。
     * 筛的是**所属客户**的最后跟进时间，不是联系人自己的动作流水。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastFollowupStart;

    /** 所属客户最后跟进时间上界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastFollowupEnd;

    /** create_time 下界（含） */
    private LocalDate dateStart;

    /** create_time 上界（含） */
    private LocalDate dateEnd;

    /**
     * 排序字段（BP-02）。
     * 传的是「列引用白名单」里的 key，白名单外的字段会被忽略并回落到默认排序。
     */
    private String orderBy;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;
}
