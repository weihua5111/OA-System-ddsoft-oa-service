package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/**
 * 20261009-chenweihua
 * FeRsvCredential 持久化对象（fe_rsv_credential）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_credential")
public class FeRsvCredentialPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private String credentialType;

    private String token;

    private String dynamicToken;

    private String qrUrl;

    private String qrMode;

    private String qrPayload;

    private String qrImageUrl;

    private Integer dynamicRefreshSec;

    private LocalDateTime qrExpireAt;

    private LocalDateTime validFrom;

    private LocalDateTime validTo;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String zones;

    private Long bindGateId;

    private String consumeMode;

    private String singleUse;

    private String status;

    private Long issuerId;

    private LocalDateTime usedTime;

    private Long usedGateId;

    private String revokeReason;

    private String extRef;

    private Integer version;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}
