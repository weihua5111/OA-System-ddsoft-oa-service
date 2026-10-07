package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.AesStringTypeHandler;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * 支付渠道配置。
 * 20261007-chenweihua：对应 fe_rsv_pay_channel。
 *
 * <p><b>敏感项清单</b>：DDL 注释点名 {@code cert_path} / {@code private_key_path} 必须加密存储。
 * 本类进一步把 {@code merchant_no} / {@code app_id} 一并视为敏感——
 * 商户号与 AppID 虽然不是私钥，但拿到就能发起伪造的支付请求，
 * 在后台管理页以明文回显等于把可利用的凭据摊给任何有查看权限的人。
 *
 * <p><b>加密落在 TypeHandler 而不是注解</b>：项目已有
 * {@code org.flowengine.common.encrypt} 的 {@code @EncryptField} 拦截器，
 * 但它拦截的是 {@code ParameterHandler#setParameters}，只覆盖写库方向，
 * 且解密要靠同一份配置密码——密码一旦轮换，历史密文全部解不开且无迁移路径。
 * 本类改用 TypeHandler（与 JsonbTypeHandler 同一机制），密钥单独配置项管理，
 * 且**解密失败返回空值而非抛异常**，避免一条坏数据让整个列表接口 500。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_pay_channel")
public class FeRsvPayChannel implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    /** 渠道：wechat/alipay/unionpay/corporate/offline */
    private String channel;

    /** 商户号，敏感，加密存储 */
    @TableField(typeHandler = AesStringTypeHandler.class)
    private String merchantNo;

    /** 应用 ID，敏感，加密存储 */
    @TableField(typeHandler = AesStringTypeHandler.class)
    private String appId;

    /** 证书路径，敏感，加密存储 */
    @TableField(typeHandler = AesStringTypeHandler.class)
    private String certPath;

    /** 私钥路径，敏感，加密存储 */
    @TableField(typeHandler = AesStringTypeHandler.class)
    private String privateKeyPath;

    /** 网关地址，非敏感：配置错了要能查出来 */
    private String apiUrl;

    /** 回调地址，非敏感 */
    private String notifyUrl;

    /** 起付金额 */
    private BigDecimal minAmount;

    /** 费率，如 0.0060 表示 0.6% */
    private BigDecimal feeRate;

    /** 结算账号 */
    private String settleAccount;

    /** 是否支持原路退：0 不支持（只能线下退）/ 1 支持 */
    private String refundSupport;

    /** 优先级，数字小的优先选 */
    private Integer priority;

    /**
     * 沙箱开关：1 走沙箱 / 0 走生产。
     * 默认 1 是刻意的——新增渠道若默认生产，配错商户号就会直接收真钱，
     * 而测试阶段发现「怎么真的扣了钱」通常已经晚了。
     */
    private String sandbox;

    private String enabled;

    private String remark;

    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    /**
     * 是否走沙箱。
     */
    public boolean sandboxMode() {
        // 空值按沙箱处理：没配开关时宁可走沙箱，也不能默认收真钱
        return sandbox == null || !"0".equals(sandbox);
    }

    /**
     * 是否已启用。
     */
    public boolean enable() {
        return "1".equals(enabled);
    }

    /**
     * 是否支持原路退。
     */
    public boolean refundable() {
        return "1".equals(refundSupport);
    }

    /**
     * 手续费金额。
     *
     * @param amount 订单金额
     * @return 手续费，amount 为空或费率为空时返回 0
     */
    public BigDecimal feeOf(BigDecimal amount) {
        if (amount == null || feeRate == null || amount.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        // 保留 2 位：按分收手续费是行业惯例，多一位会让对账出现分级尾差
        return amount.multiply(feeRate).setScale(2, RoundingMode.HALF_UP);
    }
}