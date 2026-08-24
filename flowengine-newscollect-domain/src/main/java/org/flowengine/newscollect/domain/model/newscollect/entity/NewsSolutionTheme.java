package org.flowengine.newscollect.domain.model.newscollect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NewsSolutionTheme entity - represents a theme/special topic for news solutions
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NewsSolutionTheme {

    private static final long serialVersionUID = 1L;

    public NewsSolutionTheme() {
    }

    public NewsSolutionTheme(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Theme title */
    private String title;

    /** Theme introduction/description */
    private String introduction;

    /** Banner image URL */
    private String banner;

    /** Column dictionary ID */
    private String columnDictId;

    /** Create time */
    private LocalDateTime createTime;

    /** Update time */
    private LocalDateTime updateTime;

    /** Delete flag: 0-normal, 1-deleted */
    @TableLogic
    private Integer deleteFlag;
}
