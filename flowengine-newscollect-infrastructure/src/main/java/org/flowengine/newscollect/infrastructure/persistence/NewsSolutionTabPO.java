package org.flowengine.newscollect.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NewsSolutionTab persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_news_solution_tab")
public class NewsSolutionTabPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String tabName;

    private String newsList;

    private String newsCollects;

    private Long parentId;

    private Long newsSolutionId;

    private Integer deleteFlag;

    private Integer sort;
}
