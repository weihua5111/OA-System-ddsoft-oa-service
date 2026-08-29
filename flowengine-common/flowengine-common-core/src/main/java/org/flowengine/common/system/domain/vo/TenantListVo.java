package org.flowengine.common.system.domain.vo;

import lombok.Data;
import java.io.Serializable;

@Data
public class TenantListVo implements Serializable {
    private String tenantId;
    private String tenantName;
    private String tenantType;
    private String domain;
    private String status;
}
