package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付配置实体
 * 存储支付通道、微信等支付配置信息
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_payment_config")
public class PaymentConfigEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 配置类型：alipay-支付宝，wechat-微信
     */
    private String configType;

    /**
     * 是否启用：0-禁用 1-启用
     * 注意：数据库使用 enabled 字段，非 status
     */
    private String status;

    /**
     * 是否启用（数据库字段）
     */
    private String enabled;

    /**
     * APPID
     */
    private String appId;

    /**
     * 商户号
     */
    private String merchantId;

    /**
     * 应用私钥
     */
    private String privateKey;

    /**
     * 支付宝公钥
     */
    private String alipayPublicKey;

    /**
     * 签名方式：RSA2
     */
    private String signType;

    /**
     * 编码格式：UTF-8
     */
    private String charset;

    /**
     * 支付网关
     */
    private String gatewayUrl;

    /**
     * 回调地址
     */
    private String notifyUrl;

    /**
     * 退款回调地址
     */
    private String refundNotifyUrl;

    /**
     * API密钥（微信使用）
     */
    private String apiKey;

    /**
     * API密钥序列号（微信使用）
     */
    private String apiKeySerialNo;

    /**
     * 银行转账账号
     */
    private String bankAccount;

    /**
     * 银行名称
     */
    private String bankName;

    /**
     * 开户名
     */
    private String accountName;

    /**
     * 备注
     */
    private String remark;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 租户ID
     */
    private Long tenantId;

    /**
     * 创建者
     */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标志：0-未删除，1-已删除
     */
    @TableLogic
    private String delFlag;

    /**
     * 乐观锁版本
     */
    @Version
    private Integer version;
}

