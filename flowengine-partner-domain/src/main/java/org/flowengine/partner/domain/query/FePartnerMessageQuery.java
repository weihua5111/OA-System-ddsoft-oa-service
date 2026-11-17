package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 站内信列表查询条件（契约 05 卷 §5.9 notify 读面 / 附录 A.100.18，真源 demo/notify.ts messagesOf）。
 * 20261116-chenweihua：category/keyword/onlyUnread 过滤；默认排序 read ASC（未读优先）→ createdAt DESC → id ASC。
 */
@Data
@Accessors(chain = true)
public class FePartnerMessageQuery {

    /** 分类精确：system/approval/expiry/risk/performance/biz */
    private String category;

    /** 关键字：标题 / 正文模糊（OR） */
    private String keyword;

    /** 仅未读（true 时只查 read=false） */
    private Boolean onlyUnread;

    /** 排序字段（白名单：category/level/createdAt/read/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}