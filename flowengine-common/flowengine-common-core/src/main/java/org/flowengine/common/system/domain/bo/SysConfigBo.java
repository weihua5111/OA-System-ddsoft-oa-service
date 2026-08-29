package org.flowengine.common.system.domain.bo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysConfigBo implements Serializable {
    private Long configId;
    private String configName;
    private String configKey;
    private String configValue;
    private String configType;
}
