package org.flowengine.note.domain.model.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteLabel entity - note labels (private/public)
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NoteLabel {

    private static final long serialVersionUID = 1L;

    public NoteLabel() {
    }

    public NoteLabel(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** User ID */
    private Long userId;

    /** Label name */
    private String noteLabel;

    /** Label type: 0-private, 1-public */
    private String noteLabelType;

    /** Create time */
    private LocalDateTime createTime;

    /** Private label type */
    public static final String LABEL_TYPE_PRIVATE = "0";

    /** Public label type */
    public static final String LABEL_TYPE_PUBLIC = "1";
}
