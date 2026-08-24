package org.flowengine.newscollect.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NewsSolutionTheme persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_news_solution_theme")
public class NewsSolutionThemePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String title;

    private String introduction;

    private String banner;

    private String columnDictId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
