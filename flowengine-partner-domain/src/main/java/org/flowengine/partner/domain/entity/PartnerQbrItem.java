package org.flowengine.partner.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * QBR 改进项（契约 01 卷 §1.3 qbrReview/item 动作，demo governance.ts QbrItem 逐字）。
 * 20261116-chenweihua：不是独立资源 —— 随 {@link FePartnerQbrReview#getItems()} 落 text JSON，
 * 无独立表、无审计列、无乐观锁；id 是前端生成的字符串标识（如 qi_new_xxx），不是雪花。
 *
 * <p>7 字段：id / title / category / owner / due / status / conclusion。
 * status ∈ open|doing|done|closed；<b>未闭环口径 = open|doing</b>（清单/页面/侧边栏徽标共用）。
 */
@Data
@Accessors(chain = true)
public class PartnerQbrItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 改进项标识（前端生成字符串，upsert 键） */
    private String id;

    /** 改进项标题 */
    private String title;

    /** 分类（自由文本） */
    private String category;

    /** 责任人 */
    private String owner;

    /** 到期日 yyyy-MM-dd */
    private String due;

    /** qbr_item_status 枚举：open / doing / done / closed */
    private String status;

    /** 闭环结论 */
    private String conclusion;
}
