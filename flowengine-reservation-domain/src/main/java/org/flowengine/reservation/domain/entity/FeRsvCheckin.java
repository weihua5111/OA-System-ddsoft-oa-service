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
 * 签到记录。
 * 20261007-chenweihua：一单可多次签到（补签、重复扫码），故独立成表而非在订单上盖一个时间——
 * 「他到底几点到的、用哪种方式、有没有迟到」是爽约争议的判定依据，
 * 只留一个最新时间会把争议现场抹掉。
 *
 * <p>result=late 表示迟到但在容忍分钟内，仍算签到成功，不计爽约。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_checkin")
public class FeRsvCheckin implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    /** qrcode 二维码 / code 核销码 / location 定位 / manual 手动，见 CheckinModeEnum */
    private String checkinType;

    private LocalDateTime checkinTime;

    /** 定位签到时的经纬度与精度 JSON */
    private String location;

    private String deviceInfo;
    private Long photoOssId;
    private Long operatorId;

    /** success 成功 / late 迟到 / failed 失败（不在窗口或位置不符） */
    private String result;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
