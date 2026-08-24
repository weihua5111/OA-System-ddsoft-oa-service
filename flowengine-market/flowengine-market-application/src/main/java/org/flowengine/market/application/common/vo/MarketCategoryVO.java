package org.flowengine.market.application.common.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * ??VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MarketCategoryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private String description;
    private String module;
    private Integer sortOrder;
    private Integer priority;
}
