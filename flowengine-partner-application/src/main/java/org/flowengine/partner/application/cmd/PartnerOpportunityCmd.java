package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 专项商机报备入参（契约 05 卷 §5.2 POST /partner/opportunity）。
 *
 * <p>20261116-chenweihua：仅 qualified 伙伴可报备；stage 缺省 lead、source 缺省「伙伴报备」、
 * owner 缺省登录昵称、createdAt 缺省今天、oppNo 服务端生成 OPP+雪花。
 * 契约未定义商机修改端点，故无 id/version。</p>
 */
@Data
public class PartnerOpportunityCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 报备伙伴主档 id（必选，必须 qualified） */
    private Long partnerId;
    /** 商机名称（必填） */
    private String title;
    /** 客户名称（必填） */
    private String customerName;
    /** 区域（必填） */
    private String region;
    /** 产品线（必填） */
    private String line;
    /** 预计金额（万元，必须大于 0） */
    private BigDecimal expectedAmount;
    /** 预计关闭日期 yyyy-MM-dd（必须晚于今天） */
    private String expectedCloseAt;
    /** 来源（缺省「伙伴报备」，不做枚举校验，demo 宽松口径） */
    private String source;
    /** 我方负责人姓名文本（缺省登录昵称） */
    private String owner;
    private String remark;
}