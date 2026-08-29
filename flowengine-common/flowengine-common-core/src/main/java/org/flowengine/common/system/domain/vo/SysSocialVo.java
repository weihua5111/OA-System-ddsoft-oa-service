package org.flowengine.common.system.domain.vo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysSocialVo implements Serializable {
    private Long socialId;
    private Long userId;
    private String socialName;
    private String socialType;
    private String openId;
    private String status;
}
