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
 * 抢单池。
 * 20261007-chenweihua：自动派单无人可派时，把单丢进池子让受约人自己抢，
 * 比干等到 SLA 超时再告警有效得多。
 *
 * <p><b>先到先得靠一条条件更新保证</b>（见 FeRsvGrabPoolRepository#claim）：
 * {@code UPDATE ... SET claimed_by=?, status='claimed', version=version+1
 * WHERE order_id=? AND status='in_pool' AND version=?}。
 * 影响行数 0 就是被别人抢走了——先查后写在高并发下必然出现两人同时看到「可抢」，
 * 结果是后写的覆盖先写的，先点的人拿到成功提示却被别人的名字顶掉。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_grab_pool")
public class FeRsvGrabPool implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;
    private Long serviceId;
    private String bizForm;

    private LocalDateTime enterPoolTime;
    private LocalDateTime grabDeadline;

    private Long claimedBy;
    private LocalDateTime claimedTime;

    /** 每人同时可抢上限，0 表示不限 */
    private Integer maxPerPerson;

    /** in_pool 在池 / claimed 已抢 / expired 超时 / converted 转人工 */
    private String status;

    /** 抢单用的乐观锁 */
    private Integer version;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
