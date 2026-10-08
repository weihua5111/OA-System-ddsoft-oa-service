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
 * 数字凭证 / 通行码（访客通行码 / 报名电子票 / 服务核销码统一）。
 * 20261007-chenweihua：P5，对应功能方案 §8.2.34 与表 fe_rsv_credential。
 *
 * <p>三类凭证共用一张表，靠 credentialType 区分——它们本质都是
 * 「确认/审批后下发的、带有效期与防伪签名的数字凭证」，分三张表只会把
 * 核验、撤销、过期三套逻辑复制三份。
 *
 * <p>合规基线：明文姓名与证件号绝不进入 token / qrPayload；
 * 防截屏靠「短时效 dynamicToken + 实时状态校验 + 一次性核销」三重机制。
 *
 * <p>zones 为 jsonb 列，声明为 String 承接（与 FeRsvPortal 同一约定），
 * 读写走 {@code FeRsvCredentialMapper} 的手写 SQL ::jsonb cast。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_credential")
public class FeRsvCredential implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 关联预约单 */
    private Long orderId;

    /** visitor_pass / registration_ticket / service_voucher */
    private String credentialType;

    /** 随机可撤销令牌（全局唯一） */
    private String token;

    /** 动态令牌：关联 token、独立短时效，用于二维码动态 URL */
    private String dynamicToken;

    /** 动态二维码编码的访问 URL：{baseUrl}/reservation/qr/{dynamicToken} */
    private String qrUrl;

    /** dynamic 动态 URL（默认）/ static_inline 静态内联图（离线可扫） */
    private String qrMode;

    /** 静态模式签名内容（含 token/orderId/expire/zones 的 HMAC 串），动态模式为空 */
    private String qrPayload;

    /** 静态模式内联图片地址 */
    private String qrImageUrl;

    /** 动态码刷新周期（秒），默认 60 */
    private Integer dynamicRefreshSec;

    /** 当前 dynamicToken 失效时间（短时效防截屏） */
    private LocalDateTime qrExpireAt;

    private LocalDateTime validFrom;
    private LocalDateTime validTo;

    /** 可通行/适用区域 JSON（最小权限：访客证不自动获得全域权限） */
    private String zones;

    /** 绑定核验门禁点（跨点不可用） */
    private Long bindGateId;

    /** once 一次性核销 / auto 可重复 */
    private String consumeMode;

    /** 是否一次性（= consumeMode=once 的冗余快查字段） */
    private String singleUse;

    /** issued / active / used / revoked / expired */
    private String status;

    private Long issuerId;
    private LocalDateTime usedTime;
    private Long usedGateId;

    /** cancel / reschedule / expired / manual */
    private String revokeReason;

    /** 外部门禁系统凭证号（厂商对接用） */
    private String extRef;

    /** 乐观锁。换码与核销并发时靠它防重复核销 */
    private Integer version;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
