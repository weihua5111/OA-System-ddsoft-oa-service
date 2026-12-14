package org.flowengine.infrastructure.avue.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** fe_avue_freeflow_cc 持久化对象（M4 avue 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("fe_avue_freeflow_cc")
public class FreeFlowCcPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long instId;

    /** 关联触发任务；实例级抄送（apply 时）为 null */
    private Long taskId;

    private String userId;

    private String userName;

    private Integer readFlag;

    private LocalDateTime createTime;

    private Integer delFlag;
}
