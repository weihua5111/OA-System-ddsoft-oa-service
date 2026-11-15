package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20261115-chenweihua：P1-03 文件存储配额 PO。
 * quota_bytes：-1=不限制；>=0=上限字节数。已用容量实时 SUM，不落地。
 */
@Data
@TableName("fe_file_quota")
public class FeFileQuotaPO implements Serializable {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String subjectType;

    private String subjectId;

    private Long quotaBytes;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}