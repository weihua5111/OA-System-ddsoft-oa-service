package org.flowengine.newscollect.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NewsSolution persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_news_solution")
public class NewsSolutionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String title;

    private Integer isTop;

    private Integer isStat;

    private String columnDictId;

    private String typeDictId;

    private String backImg;

    private String coverImg;

    private String topImg;

    private String introduction;

    private Integer deleteFlag;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
