package org.flowengine.note.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteAppendixRel persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_note_appendix_rel")
public class NoteAppendixRelPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long noteId;
    private String appendixName;
    private String appendixRelPath;
    private String appendixAbsPath;
    private String appendixSize;
    private LocalDateTime createTime;
}
