package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 开放平台插件安装与版本留痕，签名与清单摘要分离保存。 */
@Data
@TableName("sys_d9_open_plugin")
public class SysD9OpenPlugin implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String pluginCode;
    private String version;
    private String previousVersion;
    private String status;
    private String manifestSha256;
    private String signature;
    private String grantedScopes;
    private String requestKey;
    private Long installedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
