package org.flowengine.pm.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_activity 实体（20261127-chenweihua：PM 通用项目管理） */
@Data
@Accessors(chain = true)
@TableName("pm_activity")
public class PmActivity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Long projectId;
    private String targetType;
    private Long targetId;
    private String action;
    private String fieldDiffs;
    private Long operatorId;
    private String operatorName;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

}
