package org.flowengine.infrastructure.pm.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_worklog 持久化对象（M4 pm P3：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("pm_worklog")
public class PmWorklogPO {


    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;
    private Long taskId;
    private Long userId;
    private String userName;
    private LocalDate workDate;
    private BigDecimal hours;
    private String workType;
    private String remark;
    private String status;
    private Long approverId;
    private String approverName;
    private LocalDateTime approvedAt;
    private String rejectReason;
    private Long redFlushOf;
    private Integer version;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 逻辑删除（0存在 1删除）：显式过滤，不用 @TableLogic（手动 SqlSessionFactory 下行为不确定） */
    private String delFlag;

    // 20261212-chenweihua：纯规则自 PmWorklogApplicationService 收进实体，文案与校验顺序逐字不变
    /** 单条上限 24h：一天物理上限 */
}
