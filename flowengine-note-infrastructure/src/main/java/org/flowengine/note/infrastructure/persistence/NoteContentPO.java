package org.flowengine.note.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteContent persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_note_content")
public class NoteContentPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;
    private String noteContent;
    private Long notePriId;
    private String noteVersion;
    private String noteDirectory;
    private String noteLabe;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
