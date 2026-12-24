package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 参数配置版本视图。 */
@Data
public class SysConfigVersionVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long versionId;
    private Long configId;
    private String configKey;
    private String configName;
    private String configValue;
    private String configType;
    private Integer versionNo;
    private String changeType;
    private Long rollbackFrom;
    private Long createdBy;
    private LocalDateTime createdAt;
}