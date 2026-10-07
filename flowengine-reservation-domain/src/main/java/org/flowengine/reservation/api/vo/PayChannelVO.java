package org.flowengine.reservation.api.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付渠道配置对外视图。
 * 20261007-chenweihua：DDL 明确「任何 VO 不得回传原值」，本类<b>不声明</b>
 * merchantNo / appId / certPath / privateKeyPath 四个字段——
 * 不是靠赋 null，而是根本不存在这个字段，
 * 序列化时无论怎么用都不会把密文或明文带出去。
 *
 * <p><b>为什么不用 {@code @JsonIgnore} 标注实体字段</b>：那样实体上的敏感字段还在，
 * 任何人拿到实体直接调 {@code toString()} 或用别的序列化器（如日志 MDC、MapStruct 兜底转换）
 * 就可能泄露。字段不存在是最强的保证。
 *
 * <p>用掩码形式回传「配没配」而不是完全隐藏：运维需要知道
 * 「微信渠道的商户号填了没有」，否则只能靠猜。掩码只暴露首尾各若干位。
 */
@Data
public class PayChannelVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    /** wechat/alipay/unionpay/corporate/offline */
    private String channel;

    /**
     * 商户号掩码，如 {@code 1900****5678}；未配置返回 null。
     * 后端拿到的是解出来的明文，但 VO 层面永远只有掩码。
     */
    private String merchantNoMask;

    /** 应用 ID 掩码；未配置返回 null */
    private String appIdMask;

    /**
     * 证书与私钥是否已配置（只回布尔，不回路径）。
     * 路径本身也是敏感项：证书路径能暴露服务器目录结构，
     * 私钥路径更是直接告诉攻击者去哪个文件下手。
     */
    private Boolean certConfigured;

    private Boolean privateKeyConfigured;

    /** 网关地址，非敏感：配置错了要能查出来 */
    private String apiUrl;

    private String notifyUrl;

    private BigDecimal minAmount;

    private BigDecimal feeRate;

    private String settleAccount;

    private String refundSupport;

    private Integer priority;

    private String sandbox;

    private String enabled;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
