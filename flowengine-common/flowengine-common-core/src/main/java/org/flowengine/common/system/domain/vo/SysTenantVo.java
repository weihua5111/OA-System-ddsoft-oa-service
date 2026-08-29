package org.flowengine.common.system.domain.vo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysTenantVo implements Serializable {
    private Long tenantId;
    private String tenantIdValue;
    private String tenantName;
    private String tenantType;
    private String domain;
    private String status;
}
