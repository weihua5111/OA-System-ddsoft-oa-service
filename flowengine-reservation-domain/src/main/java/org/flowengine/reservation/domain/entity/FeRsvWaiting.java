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
 * 候补队列。
 * 20261007-chenweihua：时段满了不是直接拒绝，而是让用户排队——
 * 有人取消时按 seq 升序通知首位，offer_expire_time 超时顺延下一位。
 * 这是「预约系统能不能真的用起来」的关键体验点，热门科室全靠它。
 *
 * <p>唯一约束 (slot_id, user_id) 防同一人重复排队：
 * 重复排队会让他拿到两个递补名额，等于变相插队。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_waiting")
public class FeRsvWaiting implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;
    private Long resourceId;
    private Long slotId;
    private Long userId;
    private Long deptId;

    /** 队列序号，升序递补 */
    private Integer seq;

    /** waiting 排队中 / offered 已通知待确认 / converted 已转成订单 / expired 超时作废 / cancelled 已退出 */
    private String status;

    private LocalDateTime offerTime;
    private LocalDateTime offerExpireTime;

    /** 通知次数，超过阈值不再打扰 */
    private Integer notifyCount;

    /** 递补成功后生成的订单号 */
    private Long orderId;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
