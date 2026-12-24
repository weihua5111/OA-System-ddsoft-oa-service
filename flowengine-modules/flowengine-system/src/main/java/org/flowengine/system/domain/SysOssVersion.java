package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 文件版本快照。 */
@Data
@TableName("sys_oss_version")
public class SysOssVersion implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "version_id", type = IdType.AUTO)
    private Long versionId;
    private String tenantId;
    private Long ossId;
    private String fileName;
    private String originalName;
    private String fileSuffix;
    private String url;
    private String service;
    private String module;
    private Long fileSize;
    private String contentType;
    private Integer versionNo;
    private String changeType;
    private Long createdBy;
    private LocalDateTime createdAt;
}