package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTag;

/**
 * 标签字典（P2-05）
 *
 */
@Data
@TableName("collab_tag")
public class CollabTagPO implements CollabTag, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String name;

    private String color;

    private Integer useCount;
    private Long createBy;

    private LocalDateTime createTime;

    private Integer delFlag;

    private String tenantId;
}
