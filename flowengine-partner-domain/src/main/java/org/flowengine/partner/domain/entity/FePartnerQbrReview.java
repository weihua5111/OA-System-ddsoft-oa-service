package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 伙伴 QBR 季度业务评审（契约 01 卷资源 qbrReview，表 fe_partner_qbr_review）。
 * 20261116-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导。
 *
 * <p>纯 POJO；对外字段以附录 A.18 为准
 * （id/partnerId/period/reviewDate/attendees/score/status/summary/items）。
 * 日期 yyyy-MM-dd 用 String 承接。
 *
 * <p><b>items 落 text 列</b>（契约 00 卷 §4：JSON 一律 text），形状 {@link PartnerQbrItem}[]，
 * 必须挂 {@link JsonTextSerializer} 输出数组。create 强制 status='draft' / items=[]（demo addQbr）；
 * item 动作按 item.id upsert；publish 置 published 无守卫。未闭环口径 = open|doing。
 */
@Data
@Accessors(chain = true)
public class FePartnerQbrReview implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 评审期间（如 2026-Q3） */
    private String period;

    /** 评审日期 yyyy-MM-dd */
    private String reviewDate;

    /** 参会人（自由文本） */
    private String attendees;

    /** 综合得分 0-100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal score;

    /** qbr_status 枚举：draft / published / archived（create 强制 draft） */
    private String status;

    /** 评审纪要 */
    private String summary;

    /** 改进项 QbrItem[] JSON 文本（id/title/category/owner/due/status/conclusion） */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String items;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    @JsonIgnore
    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
