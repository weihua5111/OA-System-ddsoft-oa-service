package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴主档列表查询条件（契约 01 卷 §1.2 GET /partner/info/list）。
 * 20261115-chenweihua：查询条件对象放领域层，基础设施与应用层共用同一份定义 ——
 * 两边各写一份必然出现「列表页能筛出来、导出却筛不出来」的口径分叉。
 *
 * <p>字段名与契约入参逐字一致（sort 而非 orderBy），Controller 直接绑定。
 */
@Data
@Accessors(chain = true)
public class FePartnerQuery {

    /** 关键字：名称 / 简称 / 编号 / 信用代码 模糊 */
    private String keyword;

    /** partner_status 枚举 */
    private String status;

    /** partner_role_type 枚举：命中 roles 数组里任一角色的 type */
    private String role;

    /** A~E：命中 roles 数组里任一角色的 grade */
    private String grade;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 归属人；显式传入时优先于 scope 收敛，不叠加 */
    private Long ownerId;

    /** 归属部门；显式传入时优先于 scope 收敛，不叠加 */
    private Long deptId;

    /** 排序字段（白名单：name/partnerNo/status/annualAmount/riskScore/lastFollowTime/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;
}