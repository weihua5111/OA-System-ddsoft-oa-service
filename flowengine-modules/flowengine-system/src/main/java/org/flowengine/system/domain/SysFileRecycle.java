package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 文件回收站记录。 */
@Data
@TableName("sys_file_recycle")
public class SysFileRecycle implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "recycle_id", type = IdType.AUTO)
    private Long recycleId;
    private String tenantId;
    private Long ossId;
    private String originalName;
    private String url;
    private String status;
    private Long deletedBy;
    private LocalDateTime deletedAt;
    private LocalDateTime restoredAt;
    private LocalDateTime purgedAt;
}