package org.flowengine.note.domain.model.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteTotal entity - main note entity with content, directory and labels
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NoteTotal {

    private static final long serialVersionUID = 1L;

    public NoteTotal() {
    }

    public NoteTotal(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** User ID */
    private Long userId;

    /** Note content (rich text/Markdown) */
    private String noteContent;

    /** Note directory/path */
    private String noteDirectory;

    /** Note labels (JSON array) */
    private String noteLabel;

    /** Note title */
    private String noteTitle;

    /** Label type: 0-private, 1-public */
    private String noteLabelType;

    /** Parent note ID for hierarchy */
    private Long noteParentId;

    /** Sort order */
    private String noteSort;

    /** Shared users (JSON array) */
    private String noteShareUser;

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
    private Integer delFlag;

    /** Pinned flag: 0-no, 1-yes */
    private Integer isTop;

    /** Starred flag: 0-no, 1-yes */
    private Integer isStar;

    /** Private label type */
    public static final String LABEL_TYPE_PRIVATE = "0";

    /** Public label type */
    public static final String LABEL_TYPE_PUBLIC = "1";

    /**
     * Check if private label
     */
    public boolean isPrivateLabel() {
        return LABEL_TYPE_PRIVATE.equals(noteLabelType);
    }

    /**
     * Check if public label
     */
    public boolean isPublicLabel() {
        return LABEL_TYPE_PUBLIC.equals(noteLabelType);
    }

    /**
     * Mark as public label
     */
    public void markPublic() {
        this.noteLabelType = LABEL_TYPE_PUBLIC;
    }

    /**
     * Mark as private label
     */
    public void markPrivate() {
        this.noteLabelType = LABEL_TYPE_PRIVATE;
    }

    // 20261212-chenweihua 归属/删除判定与创建、更新缺省收进实体，仓储编排留领域服务；拒绝文案由各入口传入
    public boolean isOwnedBy(Long userId) {
        return this.userId != null && this.userId.equals(userId);
    }

    public void requireOwnedBy(Long userId, String message) {
        if (!isOwnedBy(userId)) {
            throw new SecurityException(message);
        }
    }

    public boolean isDeleted() {
        return delFlag != null && delFlag == 1;
    }

    public void initForCreate(Long userId, String title, String content, String directory) {
        this.userId = userId;
        this.noteTitle = title;
        this.noteContent = content;
        this.noteDirectory = directory;
        this.noteLabelType = LABEL_TYPE_PRIVATE;
        this.delFlag = 0;
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /** 更新只覆盖入参三字段（null 同样覆盖，沿用存量口径），校验的是 patch 新值而非旧值 */
    public void applyUpdate(String title, String content, String directory, Long userId) {
        this.noteTitle = title;
        this.noteContent = content;
        this.noteDirectory = directory;
        this.updateBy = userId;
        this.updateTime = LocalDateTime.now();
    }
}
