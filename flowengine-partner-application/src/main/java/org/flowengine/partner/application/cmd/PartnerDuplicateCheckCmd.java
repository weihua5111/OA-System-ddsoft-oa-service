package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴查重入参（契约 01 卷 §1.2 POST /partner/info/duplicate-check）。
 * 20261116-chenweihua：creditCode 精确匹配 + name 相似度匹配（≥0.8），都传取并集按 id 去重；
 * 全局查重不做 owner scope 收敛（唯一性是全局约束，跨部门也要查得到）。
 */
@Data
public class PartnerDuplicateCheckCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 统一社会信用代码（精确匹配） */
    private String creditCode;

    /** 伙伴名称（归一化编辑距离相似度匹配） */
    private String name;
}