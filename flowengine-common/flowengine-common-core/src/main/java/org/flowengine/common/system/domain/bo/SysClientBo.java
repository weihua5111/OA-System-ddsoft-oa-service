package org.flowengine.common.system.domain.bo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysClientBo implements Serializable {
    private String clientId;
    private String clientSecret;
    private String clientName;
    private String grantTypes;
    private String scopes;
    private String status;
}
