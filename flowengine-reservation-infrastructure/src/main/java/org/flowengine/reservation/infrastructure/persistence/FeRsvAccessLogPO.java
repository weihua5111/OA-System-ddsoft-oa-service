package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvAccessLog 持久化对象（fe_rsv_access_log）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_access_log")
public class FeRsvAccessLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long credentialId;

    private Long orderId;

    private String verifyMode;

    private Long gateId;

    private Long applicantId;

    private String applicantType;

    private String result;

    private String reason;

    private LocalDateTime verifyTime;

    private String deviceIp;

}
