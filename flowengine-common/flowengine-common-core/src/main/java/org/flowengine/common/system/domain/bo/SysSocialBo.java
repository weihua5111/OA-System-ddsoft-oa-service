package org.flowengine.common.system.domain.bo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysSocialBo implements Serializable {
    private Long userId;
    private String socialType;
    private String openId;
    private String status;
}
