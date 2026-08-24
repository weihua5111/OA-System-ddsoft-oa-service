package org.flowengine.admin.domain.model.meeting.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议室实体 - 对应表 oa_meeting_room
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_meeting_room")
public class OaMeetingRoomEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 会议室名称 */
    private String name;

    /** 会议室地点 */
    private String address;

    /** 会议室类型 */
    private String type;

    /** 会议室容量 */
    private Integer capacity;

    /** 会议室设备 */
    private String device;

    /** 归属公司ID */
    private Long companyId;

    /** 备注 */
    private String memo;

    /** 开放日(逗号分隔，如"1,2,3,4,5"表示周一至周五) */
    private String openDays;

    /** 开始开放时间 */
    private String beginOpenTime;

    /** 结束开放时间 */
    private String endOpenTime;

    /** 排序号 */
    private Integer sortNum;

    /** 状态: 0-停用, 1-启用 */
    private String status;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================

    public static final String STATUS_DISABLED = "0";
    public static final String STATUS_ENABLED = "1";
}
