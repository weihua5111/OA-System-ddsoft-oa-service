package org.flowengine.api.market.product.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 通用字典DTO
 */
@Data
public class DictDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String label;
    private String value;
}
