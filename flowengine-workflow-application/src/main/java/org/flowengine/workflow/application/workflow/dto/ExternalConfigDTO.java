package org.flowengine.workflow.application.workflow.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 外部系统配置DTO - 用于Controller层接收参数
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class ExternalConfigDTO {

    private Long id;

    private String configId;

    @NotBlank(message = "外部系统标识不能为空")
    private String externalSystem;

    private String apiKey;

    private String secretKey;

    private String callbackUrl;

    private Integer status;

    private String description;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer delFlag;
}
