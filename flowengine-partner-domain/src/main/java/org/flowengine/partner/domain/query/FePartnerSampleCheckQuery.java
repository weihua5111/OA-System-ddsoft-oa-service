package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 样品验证列表查询条件（契约 02 卷 §2.5，独立 owner 档）。
 *
 * <p>keyword 对 sampleNo/name/submittedBy 做 OR 模糊（demo samples.vue 关键词口径；
 * 伙伴名关键词由前端适配层在拿到伙伴名后自行过滤）。默认排序 submittedAt 降序。</p>
 */
@Data
@Accessors(chain = true)
public class FePartnerSampleCheckQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 送检单号模糊 */
    private String sampleNo;
    /** 送检伙伴精确 */
    private Long partnerId;
    /** 类别精确：material/component/finished/package */
    private String category;
    /** 状态精确：submitted/testing/passed/failed/cancelled */
    private String status;
    /** 关键词：sampleNo/name/submittedBy OR 模糊 */
    private String keyword;

    /** 排序字段（白名单：sampleNo/submittedAt/round/status/quantity） */
    private String sort;
    private String orderDirection;
}