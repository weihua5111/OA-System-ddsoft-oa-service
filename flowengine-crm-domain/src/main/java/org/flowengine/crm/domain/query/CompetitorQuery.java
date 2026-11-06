package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 竞争对手查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用。
 *
 * <p>dateStart / dateEnd 落在创建时间上：竞争对手档案没有业务日期列，
 * 只有录入时间这一个时间维度。
 *
 * <p><b>本资源不参与数据范围收敛</b>（20261106-chenweihua 定档，已写进契约 §2.2）：
 * 原型《12.2 竞争对手》是公司级情报库，页面没有「我的/下属」页签，
 * 客户详情里的竞品面板要能列出全部竞品。负责人(ownerId) 与部门(deptId) 保留为**显式筛选**，
 * 但不再有 scope 字段 —— 留着一个没人读的字段只会让人以为这个接口按人收敛。
 */
@Data
@Accessors(chain = true)
public class CompetitorQuery {

    /** 关键字：匹配竞争对手编号 / 名称 / 行业 / 城市 */
    private String keyword;

    /** 负责人（显式筛选，不是数据范围口径） */
    private Long ownerId;
    /** 归属部门 */
    private Long deptId;

    /** 创建时间起（含） */
    private LocalDate dateStart;

    /** 创建时间止（含） */
    private LocalDate dateEnd;

    /** 所属行业 */
    private String industry;

    /** 企业规模 */
    private String scale;

    /** 省份 */
    private String province;

    /** 城市 */
    private String city;
}
