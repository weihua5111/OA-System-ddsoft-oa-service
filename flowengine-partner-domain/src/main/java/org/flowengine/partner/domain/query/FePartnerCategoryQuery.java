package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴分类列表查询条件（契约 01 卷资源 category）。
 * 20261115-chenweihua：company 档豁免 owner 收敛，故无 scope/ownerId/deptId 入参。
 * 分类是树，前端一次拉全量（pageSize 500）后本地建树，parentId 仅作可选过滤。
 */
@Data
@Accessors(chain = true)
public class FePartnerCategoryQuery {

    /** 关键字：名称 / 编码 模糊 */
    private String keyword;

    /** partner_category_type 枚举：purchase / channel */
    private String type;

    /** 父分类 id（可选过滤；不传返回全部层级） */
    private Long parentId;

    /** 排序字段（白名单：sort/name/code/createTime），非法回退默认序（sort 升序） */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}