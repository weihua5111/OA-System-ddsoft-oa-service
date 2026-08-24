package org.flowengine.newscollect.domain.model.newscollect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NewsSolutionTab entity - represents a tab/category within a news solution
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NewsSolutionTab {

    private static final long serialVersionUID = 1L;

    public NewsSolutionTab() {
    }

    public NewsSolutionTab(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Tab name */
    private String tabName;

    /** News list (JSON array of news IDs) */
    private String newsList;

    /** News collections (JSON array of collection IDs) */
    private String newsCollects;

    /** Parent tab ID for nested tabs */
    private Long parentId;

    /** Associated news solution ID */
    private Long newsSolutionId;

    /** Delete flag: 0-normal, 1-deleted */
    @TableLogic
    private Integer deleteFlag;

    /** Sort order */
    private Integer sort;

    /** Root parent ID constant */
    public static final Long ROOT_PARENT_ID = 0L;

    /**
     * Check if this is a root tab
     */
    public boolean isRootTab() {
        return ROOT_PARENT_ID.equals(parentId);
    }

    /**
     * Check if this is a child tab
     */
    public boolean isChildTab() {
        return !isRootTab();
    }
}
