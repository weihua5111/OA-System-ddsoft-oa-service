package org.flowengine.partner.application.cmd;

import lombok.Data;
import org.flowengine.partner.domain.entity.PartnerQbrItem;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 伙伴 QBR 评审新增/修改入参（契约 01 卷资源 qbrReview 通用桥接）。
 * 20261116-chenweihua：create 强制 status='draft' / items=[]（demo addQbr 逐字，入参携带也覆盖）；
 * 通用 PUT 仅枚举校验（status / items[].status），无状态机守卫。
 *
 * <p>PUT 接受 items（demo 现行经通用 PUT 桥接保存改进项，接线阶段改调 item 动作端点，
 * 见契约 §1.8 注 6）；专用保存走 POST /partner/qbrReview/item。partnerId 仅新建生效。
 */
@Data
public class PartnerQbrReviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long partnerId;

    /** 评审期间（如 2026-Q3） */
    private String period;

    /** 评审日期 yyyy-MM-dd */
    private String reviewDate;

    /** 参会人（自由文本） */
    private String attendees;

    /** 综合得分 0~100 */
    private BigDecimal score;

    /** qbr_status 枚举：draft / published / archived（create 强制 draft） */
    private String status;

    /** 评审纪要 */
    private String summary;

    /** 改进项数组（create 强制 []；PUT 整体替换，逐项校验 status 枚举） */
    private List<PartnerQbrItem> items;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}