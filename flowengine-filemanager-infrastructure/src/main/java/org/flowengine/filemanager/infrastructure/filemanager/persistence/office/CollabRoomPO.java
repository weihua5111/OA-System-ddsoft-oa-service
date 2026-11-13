package org.flowengine.filemanager.infrastructure.filemanager.persistence.office;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 20261113-chenweihua：oa-office 协同房间快照，room 为主键（office:&lt;fileId&gt;），一文档一行 */
@Data
@TableName("oa_office_collab_room")
public class CollabRoomPO {

    /** 自然主键由应用给定（office:<fileId>），INPUT 显式声明，避免全局 ASSIGN_ID 雪花覆盖 */
    @TableId(value = "room", type = IdType.INPUT)
    private String room;

    private Long fileId;

    private byte[] snapshot;

    private LocalDateTime updatedAt;
}