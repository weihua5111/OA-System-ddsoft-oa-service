package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 联系人列表查询条件。
 * 20261026-chenweihua：筛选项取自契约 §4.2（customerId/ownerId/isKey）。
 *
 * <p><b>customerId 是联系人列表的主入口</b>：客户详情页要展示该客户下的全部联系人，
 * 这是联系人最常见的查询路径。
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

    /** create_time 下界（含） */
    private LocalDate dateStart;

    /** create_time 上界（含） */
    private LocalDate dateEnd;
}
