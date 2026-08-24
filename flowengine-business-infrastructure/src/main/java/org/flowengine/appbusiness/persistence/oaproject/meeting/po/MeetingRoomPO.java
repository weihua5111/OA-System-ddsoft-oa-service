package org.flowengine.appbusiness.persistence.oaproject.meeting.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 会议室持久化对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@TableName("fe_oa_meeting_room")
public class MeetingRoomPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 会议室名称 */
    private String roomName;

    /** 会议室编码 */
    private String roomCode;

    /** 会议室容量 */
    private Integer capacity;

    /** 会议室位置 */
    private String location;

    /** 会议室设备：投影仪、音响、白板等 */
    private String equipment;

    /** 会议室状态：1-可用 2-维护中 3-已停用 */
    private Integer status;

    /** 所属部门ID */
    private Long deptId;

    /** 管理员用户ID */
    private Long adminUserId;

    /** 删除标记：0-存在 1-已删除 */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
