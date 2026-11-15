package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 责任人清单（契约 MetaUser）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "责任人清单")
public class IndMetaUser {

    private String name;

    private String role;

    private String unit;

    private String lastLogin;
}
