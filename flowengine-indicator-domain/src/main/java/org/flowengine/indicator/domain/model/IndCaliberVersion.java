package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 口径版本记录（契约 CaliberVersion）。按生效期复现历史口径，变更留痕只增不改。
 */
@Data
@Schema(description = "口径版本记录")
public class IndCaliberVersion {

    private String version;

    private String effectiveFrom;

    /** 空串表示长期有效 */
    private String effectiveTo;

    private String note;

    private String operator;
}