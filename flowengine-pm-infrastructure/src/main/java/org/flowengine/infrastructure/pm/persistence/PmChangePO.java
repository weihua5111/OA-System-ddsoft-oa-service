package org.flowengine.infrastructure.pm.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_change 持久化对象（M4 pm P3：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("pm_change")
public class PmChangePO {


    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;
    private String changeCode;
    private String title;
    private String source;
    private String description;
    private String reason;
    private String impactScope;
    private Integer impactDays;
    private BigDecimal impactCost;
    private String impactResource;
    private String impactRisk;
    private String status;
    private Long decidedId;
    private String decidedName;
    private LocalDateTime decidedAt;
    private String decisionNote;
    private Long implementTaskId;
    private Long baselineId;
    private Integer version;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 逻辑删除（0存在 1删除）：显式过滤，不用 @TableLogic（手动 SqlSessionFactory 下行为不确定） */
    private String delFlag;
}
