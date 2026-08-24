package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 微博转发创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "微博转发创建DTO")
public class ForwardCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "转发理由")
    private String reason;
}
