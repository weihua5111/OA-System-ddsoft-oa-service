package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 伙伴档案合并入参（契约 01 卷 §1.2 POST /partner/info/merge）。
 * 20261116-chenweihua：strategy=merge 保留主档（被合并方逻辑删 + 资质/合同/跟进转移）；
 * keep_separate 仅建 relation（relationType='other'），不删档不转移。两种策略都写流水。
 * confirmQualified 为合格被合并方的显式确认标志（契约先行补充）。
 */
@Data
public class PartnerMergeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 保留的主档伙伴 id */
    private Long masterId;

    /** 被合并伙伴 id 列表（不得包含主档本身） */
    private List<Long> mergedIds;

    /** 合并策略：merge / keep_separate */
    private String strategy;

    /** 合格被合并方的显式确认标志（非 true 时拒绝合并合格伙伴） */
    private Boolean confirmQualified;
}