package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 标签字典（P2-05）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("collab_tag")
public class CollabTagPO implements Serializable {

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
