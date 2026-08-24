package org.flowengine.newscollect.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NewsCollect persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_news_collect")
public class NewsCollectPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String columnDictId;

    private String typeDictId;

    private String columnDictName;

    private String typeDictName;

    private String coverImg;

    private Integer sort;

    private String tagDictId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    private Integer deleteFlag;

    private String nameColour;

    private String fontSize;

    private Integer display;

    private String description;
}
