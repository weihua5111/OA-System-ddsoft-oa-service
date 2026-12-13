package org.flowengine.infrastructure.pm.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_calendar 持久化对象（M4 pm P2：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致；实体无 delFlag，列集不变）。 */
@Data
@Accessors(chain = true)
@TableName("pm_calendar")
public class PmCalendarPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private LocalDate calDate;

    private String dayType;

    private String remark;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
