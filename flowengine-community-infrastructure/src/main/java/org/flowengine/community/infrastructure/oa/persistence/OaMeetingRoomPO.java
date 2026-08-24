package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OA会议室PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_meeting_room")
@KeySequence("fe_oa_meeting_room_seq")
public class OaMeetingRoomPO extends OaBasePO {

    @TableField("room_name")
    private String roomName;

    @TableField("room_code")
    private String roomCode;

    @TableField("capacity")
    private Integer capacity;

    @TableField("location")
    private String location;

    @TableField("equipment")
    private String equipment;

    @TableField("status")
    private String status;
}
