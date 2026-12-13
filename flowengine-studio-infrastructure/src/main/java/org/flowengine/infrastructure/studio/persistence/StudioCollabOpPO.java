package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/** studio_collab_op 持久化对象（M4 studio B2 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@TableName("studio_collab_op")
public class StudioCollabOpPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String projectId;

    private Long seq;

    private String clientOpId;

    private String actorId;

    private String pageId;

    private String kind;

    private String payload;

    private LocalDateTime createTime;
}
