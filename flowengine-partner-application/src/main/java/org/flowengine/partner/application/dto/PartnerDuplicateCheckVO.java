package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 伙伴查重结果（契约 01 卷 §1.2 POST /partner/info/duplicate-check）。
 * 20261116-chenweihua：全局查重不做 owner scope 收敛（唯一性是全局约束）；
 * creditCode 精确命中 similarity=1.0 且 exact=true；name 相似度 ≥0.8 命中；
 * 两者都传取并集按 id 去重。相似度 = 1 − levenshtein/maxLen（归一化编辑距离，契约收敛）。
 */
@Data
@Accessors(chain = true)
public class PartnerDuplicateCheckVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 命中候选（按 id 去重） */
    private List<Hit> hits;

    /** 是否存在信用代码精确命中 */
    private boolean exact;

    /** 查重命中项 */
    @Data
    @Accessors(chain = true)
    public static class Hit implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;

        private String name;

        private String creditCode;

        /** 相似度 0~1（精确命中=1.0） */
        private double similarity;
    }
}