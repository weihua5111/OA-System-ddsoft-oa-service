package org.flowengine.newscollect.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NewsCollectNode persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_news_collect_node")
public class NewsCollectNodePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long parentId;

    private Long newsCollectId;

    private Integer sort;

    private String dirName;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer contentType;

    private String newsId;

    private Integer deleteFlag;
}
