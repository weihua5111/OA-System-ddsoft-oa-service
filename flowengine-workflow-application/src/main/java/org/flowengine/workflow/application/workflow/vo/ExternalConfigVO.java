package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 外部系统配置VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class ExternalConfigVO {

    private Long id;
    private String configId;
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
