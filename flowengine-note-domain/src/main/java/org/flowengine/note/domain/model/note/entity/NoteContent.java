package org.flowengine.note.domain.model.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteContent entity - note content with version history
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NoteContent {

    private static final long serialVersionUID = 1L;

    public NoteContent() {
    }

    public NoteContent(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** User ID */
    private Long userId;

    /** Note content */
    private String noteContent;

    /** Note primary ID (reference to note_total) */
    private Long notePriId;

    /** Version number */
    private String noteVersion;

    /** Note directory */
    private String noteDirectory;

    /** Note label */
    private String noteLabe;

    /** Create time */
    private LocalDateTime createTime;

    /** Update time */
    private LocalDateTime updateTime;
}
