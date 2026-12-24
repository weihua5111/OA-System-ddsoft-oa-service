package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 客户端发布版本（灰度/回滚）。 */
@Data
@TableName("sys_client_release")
public class SysClientRelease implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "release_id", type = IdType.AUTO)
    private Long releaseId;
    private String tenantId;
    private String clientId;
    private String version;
    private String downloadUrl;
    private String sha256;
    private Integer grayPercent;
    private String status;
    private Long previousReleaseId;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime publishedAt;
}
