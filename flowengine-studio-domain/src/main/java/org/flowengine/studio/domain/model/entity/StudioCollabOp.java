package org.flowengine.studio.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 协作操作日志。一条是一次字段级改动，不是整页。
 * 20260920-chenweihua
 */
@Data
@TableName("studio_collab_op")
public class StudioCollabOp {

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
