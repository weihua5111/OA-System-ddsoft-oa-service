package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** 开放 API 调用日志 Append-only；无 revision，应用层不提供 UPDATE/DELETE；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetApiCallLog extends AssetBaseEntity {

    private String accessKey;
    private String apiPath;
    private String httpMethod;
    private String requestIp;
    private String requestParams;
    private Integer responseCode;
    private Long costMs;
    private String successFlag;
    private String errorMsg;
    private LocalDateTime callTime;
}