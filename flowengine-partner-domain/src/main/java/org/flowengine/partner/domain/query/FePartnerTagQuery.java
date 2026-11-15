package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴标签列表查询条件（契约 01 卷资源 tag）。
 * 20261115-chenweihua：company 档豁免 owner 收敛，无 scope/ownerId/deptId 入参。
 */
@Data
@Accessors(chain = true)
public class FePartnerTagQuery {

    /** 关键字：标签名模糊 */
    private String keyword;

    /** 排序字段（白名单：name/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}