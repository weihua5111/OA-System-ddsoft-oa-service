package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 场景关注持久化对象（ind_scene_follow）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_scene_follow")
public class IndSceneFollowPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String sceneId;

    private Long userId;

    private String tenantId;

    private LocalDateTime createTime;
}
