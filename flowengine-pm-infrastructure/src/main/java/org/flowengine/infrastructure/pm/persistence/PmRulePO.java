package org.flowengine.infrastructure.pm.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_rule 持久化对象（M4 pm P2：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("pm_rule")
public class PmRulePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;

    private String name;

    private String triggerType;

    private String triggerConfigJson;

    private String conditionJson;

    private String actionsJson;

    private String enabled;

    private Integer version;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}
