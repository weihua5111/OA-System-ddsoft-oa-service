package org.flowengine.note.domain.model.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteAppendixRel entity - note appendix relationship
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NoteAppendixRel {

    private static final long serialVersionUID = 1L;

    public NoteAppendixRel() {
    }

    public NoteAppendixRel(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Note ID */
    private Long noteId;

    /** Appendix name */
    private String appendixName;

    /** Appendix relative path */
    private String appendixRelPath;

    /** Appendix absolute path */
    private String appendixAbsPath;

    /** Appendix size */
    private String appendixSize;

    /** Create time */
    private LocalDateTime createTime;
}
