package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 参数配置版本快照。 */
@Data
@TableName("sys_config_version")
public class SysConfigVersion implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "version_id", type = IdType.AUTO)
    private Long versionId;
    private String tenantId;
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