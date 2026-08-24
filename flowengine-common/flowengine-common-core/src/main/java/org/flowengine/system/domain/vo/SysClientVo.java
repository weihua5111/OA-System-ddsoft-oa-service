package org.flowengine.system.domain.vo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysClientVo implements Serializable {
    private Long clientId;
    private String clientIdValue;
    private String clientName;
    private String grantTypes;
    private String scopes;
    private String status;
}
