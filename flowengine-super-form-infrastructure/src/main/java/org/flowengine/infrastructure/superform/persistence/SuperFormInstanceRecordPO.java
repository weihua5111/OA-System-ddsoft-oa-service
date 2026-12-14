package org.flowengine.infrastructure.superform.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** super_form_instance_record 持久化对象（M4 super-form 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("super_form_instance_record")
public class SuperFormInstanceRecordPO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 超级表单实例ID（super_form_instance.id） */
    private Long instanceId;

    /** 业务类型（task=任务 schedule=日程 goal=目标 info=信息文章） */
    private String bizType;

    /** 业务记录ID（各域业务表主键） */
    private String bizId;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;
}
