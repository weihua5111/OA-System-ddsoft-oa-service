package org.flowengine.infrastructure.pm.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_stage 持久化对象（M4 pm P1：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("pm_stage")
public class PmStagePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;

    private String name;

    private Integer sortNo;

    private LocalDate plannedStart;

    private LocalDate plannedEnd;

    private LocalDate actualStart;

    private LocalDate actualEnd;

    private String gateChecklistJson;

    private String gateResult;

    private String gateBy;

    private LocalDateTime gateAt;

    private String status;

    private Integer version;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}
