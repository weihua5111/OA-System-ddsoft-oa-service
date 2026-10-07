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
 * 限制名单。
 * 20261007-chenweihua：爽约与恶意取消必须有代价，否则热门资源永远被占着不来。
 * 内部员工按 user_id 归集，外部人员按 external_key（手机号）归集——
 * 外部人员没有系统账号，只有手机号是稳定标识。
 *
 * <p>名单按 service_id 可空区分作用范围：为空是全系统限制，有值只限制该服务。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_blacklist")
public class FeRsvBlacklist implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    /** 外部人员的手机号，内部员工为 null */
    private String externalKey;

    /** 为空表示全系统限制 */
    private Long serviceId;

    /** system 系统自动 / manual 人工加入 */
    private String source;

    /** noshow 爽约 / cancel 频繁取消 / manual 人工 */
    private String reasonType;

    private Integer noshowCount;
    private Integer cancelCount;

    private LocalDateTime punishStart;
    private LocalDateTime punishEnd;

    /** active 生效中 / released 已解除 / expired 已到期 */
    private String status;

    private Long unlockBy;
    private LocalDateTime unlockTime;
    private String remark;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
