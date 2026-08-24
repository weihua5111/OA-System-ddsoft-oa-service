package org.flowengine.market.application.common.vo;

import java.io.Serial;
import java.io.Serializable;

/**
 * ???VO
 */
public record RankingVO(
    String id,
    String module,
    String type,
    String targetId,
    String targetName,
    Integer rankValue,
    String period,
    Integer rank,
    String icon,
    String extraData) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
