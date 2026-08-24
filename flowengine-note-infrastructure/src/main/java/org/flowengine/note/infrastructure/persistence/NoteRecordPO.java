package org.flowengine.note.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteRecord persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_note_record")
public class NoteRecordPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long noteId;
    private String accDriver;
    private String accIp;
    private String recordType;
    private String recordInfo;
    private Long userId;
    private LocalDateTime createTime;
}
