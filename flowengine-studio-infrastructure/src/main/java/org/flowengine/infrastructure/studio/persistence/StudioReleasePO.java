package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/** Studio 发布/导出记录持久化对象。不声明 tenantId，由全局租户插件统一补列与过滤。 */
@Data
@Accessors(chain = true)
@TableName("studio_release")
public class StudioReleasePO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long projectId;
    private String kind;
    private String releaseLabel;
    private String snapshotJson;
    private Integer pageCount;
    private String status;
    private String contentDigest;
    private Integer version;
    private String createdBy;
    /** 实表列为 created_at/updated_at（见 studio_release DDL），不映射会报 column "create_time" does not exist。 */
    @TableField("created_at")
    private LocalDateTime createTime;
    @TableField("updated_at")
    private LocalDateTime updateTime;
}