package org.flowengine.note.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteLabel persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_note_label")
public class NoteLabelPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;
    private String noteLabel;
    private String noteLabelType;
    private LocalDateTime createTime;
}
