package org.flowengine.studio.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 房间压实后的页快照。加入时下发，避免重放全部历史。
 * 20260920-chenweihua
 */
@Data
@TableName("studio_collab_snapshot")
public class StudioCollabSnapshot {

    @TableId(value = "project_id", type = IdType.INPUT)
    private String projectId;

    private Long seq;
    private String pages;
    private LocalDateTime updateTime;
}
