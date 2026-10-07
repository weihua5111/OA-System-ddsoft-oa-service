package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务记录（用户点名的履约三表之一）。
 * 20261007-chenweihua：回答「服务到底发生了什么」——谁、几点开始几点结束、在哪、干了什么。
 *
 * <p>与 fe_rsv_service_result 分开的原因：记录是<b>过程</b>（巡检走了一遍、会议开了两小时），
 * 结果是<b>结论</b>（设备正常、需更换配件）。二者填写人可能不同、填写时机也不同，
 * 塞进一张表会出现「结论填了过程没填」的半成品态，统计履约率时无法判断这单算不算完成。
 *
 * <p>duration_minutes 由起止时间在服务端计算，不信前端传值——前端时钟不准或被篡改时，
 * 时长会变成负数或几万分钟，而时长直接进绩效与计费。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_service_record")
public class FeRsvServiceRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;
    private String recordNo;

    private Long serviceFormId;
    private Integer serviceFormVersion;

    /** 服务表单内容快照 */
    private String serviceData;

    private LocalDateTime actualStartTime;
    private LocalDateTime actualEndTime;
    private Integer durationMinutes;

    private String place;
    private String participants;
    private String processNote;

    /** qrcode / code / location / manual，见 CheckinModeEnum */
    private String checkinType;

    private LocalDateTime checkinTime;

    /** 签到定位 JSON（经纬度与精度） */
    private String checkinLocation;

    private String abnormalFlag;
    private String abnormalReason;
    private Long operatorId;

    /** draft 暂存 / submitted 已提交 */
    private String status;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
