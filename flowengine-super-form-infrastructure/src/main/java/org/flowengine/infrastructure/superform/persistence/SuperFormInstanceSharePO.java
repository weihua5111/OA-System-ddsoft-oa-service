package org.flowengine.infrastructure.superform.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** super_form_instance_share 持久化对象（M4 super-form 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("super_form_instance_share")
public class SuperFormInstanceSharePO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 超级表单实例ID */
    private Long instanceId;

    /** 被分享人用户ID */
    private String userId;

    /** 分享人用户ID */
    private String sharedBy;

    /** 分享时间 */
    private LocalDateTime createTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;
}
