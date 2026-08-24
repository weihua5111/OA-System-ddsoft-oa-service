package org.flowengine.newscollect.domain.model.newscollect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NewsSolution entity - represents a news solution/case study
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NewsSolution {

    private static final long serialVersionUID = 1L;

    public NewsSolution() {
    }

    public NewsSolution(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Solution title */
    private String title;

    /** Is top/featured: 0-no, 1-yes */
    private Integer isTop;

    /** Is statistics enabled: 0-no, 1-yes */
    private Integer isStat;

    /** Column dictionary ID */
    private String columnDictId;

    /** Type dictionary ID */
    private String typeDictId;

    /** Background image URL */
    private String backImg;

    /** Cover image URL */
    private String coverImg;

    /** Top image URL */
    private String topImg;

    /** Introduction/description */
    private String introduction;

    /** Delete flag: 0-normal, 1-deleted */
    @TableLogic
    private Integer deleteFlag;

    /** Create time */
    private LocalDateTime createTime;

    /** Update time */
    private LocalDateTime updateTime;

    /** Top flag constant */
    public static final Integer TOP_YES = 1;

    /** Not top flag constant */
    public static final Integer TOP_NO = 0;

    /** Statistics enabled constant */
    public static final Integer STAT_ENABLED = 1;

    /** Statistics disabled constant */
    public static final Integer STAT_DISABLED = 0;

    /**
     * Check if top/featured
     */
    public boolean isTopped() {
        return TOP_YES.equals(isTop);
    }

    /**
     * Check if statistics enabled
     */
    public boolean isStatEnabled() {
        return STAT_ENABLED.equals(isStat);
    }

    /**
     * Mark as top
     */
    public void top() {
        this.isTop = TOP_YES;
    }

    /**
     * Remove top status
     */
    public void untop() {
        this.isTop = TOP_NO;
    }
}
