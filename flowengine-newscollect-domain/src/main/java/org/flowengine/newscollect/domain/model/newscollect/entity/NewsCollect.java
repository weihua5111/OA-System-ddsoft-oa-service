package org.flowengine.newscollect.domain.model.newscollect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NewsCollect entity - represents a news collection anthology
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NewsCollect {

    private static final long serialVersionUID = 1L;

    public NewsCollect() {
    }

    public NewsCollect(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Collection name */
    private String name;

    /** Column dictionary ID */
    private String columnDictId;

    /** Type dictionary ID */
    private String typeDictId;

    /** Column dictionary name */
    private String columnDictName;

    /** Type dictionary name */
    private String typeDictName;

    /** Cover image URL */
    private String coverImg;

    /** Sort order */
    private Integer sort;

    /** Tag dictionary ID */
    private String tagDictId;

    /** Creator ID */
    private Long createBy;

    /** Create time */
    private LocalDateTime createTime;

    /** Updater ID */
    private Long updateBy;

    /** Update time */
    private LocalDateTime updateTime;

    /** Delete flag: 0-normal, 1-deleted */
    @TableLogic
    private Integer deleteFlag;

    /** Name color (CSS color value) */
    private String nameColour;

    /** Font size */
    private String fontSize;

    /** Display status: 0-hidden, 1-visible */
    private Integer display;

    /** Description */
    private String description;

    /** Root parent ID constant */
    public static final Long ROOT_PARENT_ID = 0L;

    /** Default display status */
    public static final Integer DISPLAY_SHOW = 1;

    /** Default hidden status */
    public static final Integer DISPLAY_HIDE = 0;

    /**
     * Check if visible
     */
    public boolean isVisible() {
        return DISPLAY_SHOW.equals(display);
    }

    /**
     * Check if hidden
     */
    public boolean isHidden() {
        return DISPLAY_HIDE.equals(display);
    }

    /**
     * Mark as visible
     */
    public void show() {
        this.display = DISPLAY_SHOW;
    }

    /**
     * Mark as hidden
     */
    public void hide() {
        this.display = DISPLAY_HIDE;
    }
}
