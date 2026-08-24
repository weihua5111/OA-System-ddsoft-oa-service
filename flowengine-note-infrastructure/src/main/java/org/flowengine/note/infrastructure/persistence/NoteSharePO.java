package org.flowengine.note.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteShare persistence object
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_note_share")
public class NoteSharePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long noteId;
    private String noteSharePeople;
    private String noteShareObjType;
    private String noteShareAuth;
    private String noteAccAppUrl;
    private String noteAccPcUrl;
    private String shareToken;
    private LocalDateTime expireTime;
    private Integer viewCount;
    private LocalDateTime createTime;
}
