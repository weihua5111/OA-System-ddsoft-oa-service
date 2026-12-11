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

    // 20261212-chenweihua 名称校验与创建缺省收进实体；上限 100 沿用原应用层入参口径，校验顺序空白先于超长
    public static void validateName(String labelName) {
        if (labelName == null || labelName.isBlank()) {
            throw new IllegalArgumentException("Label name cannot be blank");
        }
        if (labelName.length() > 100) {
            throw new IllegalArgumentException("Label name cannot exceed 100 characters");
        }
    }

    public void initForCreate(Long userId, String labelName, String labelType) {
        this.userId = userId;
        this.noteLabel = labelName;
        this.noteLabelType = labelType != null ? labelType : LABEL_TYPE_PRIVATE;
        this.createTime = LocalDateTime.now();
    }

    public void requireOwnedBy(Long userId, String message) {
        if (this.userId == null || !this.userId.equals(userId)) {
            throw new SecurityException(message);
        }
    }
}
