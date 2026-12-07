package org.flowengine.note.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteTotal persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_note_total")
public class NoteTotalPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;
    private String noteContent;
    private String noteDirectory;
    private String noteLabel;
    private String noteTitle;
    private String noteLabelType;
    private Long noteParentId;
    private String noteSort;
    private String noteShareUser;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private Integer isTop;
    private Integer isStar;
}
