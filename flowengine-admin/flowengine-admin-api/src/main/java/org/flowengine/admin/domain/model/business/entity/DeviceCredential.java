package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 官方客户端设备凭据（20261121-chenweihua）。
 *
 * <p>只存公钥，绝不存私钥。状态流转：PENDING（enroll 后待审批）→ ACTIVE（管理员批准）
 * → REVOKED（换机/丢失吊销）。
 */
@Data
@Accessors(chain = true)
@TableName("sys_device_credential")
public class DeviceCredential implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 客户端生成的 keyId（UUID，无横杠）；验签时由 X-Device-KeyId 携带 */
    private String deviceKeyId;

    private Long userId;

    /** PEM 格式公钥 */
    private String publicKey;

    /** 公钥 DER 的 SHA-256 指纹（大写十六进制） */
    private String keyFp;

    /** 客户端 exe 的 Authenticode 签名者证书指纹 */
    private String signerFp;

    /** CPU/MAC 等设备指纹摘要；IP 仅作辅助，不作为判据 */
    private String deviceFp;

    /** PENDING / ACTIVE / REVOKED */
    private String status;

    private LocalDateTime expireTime;

    /** 租户号为字符串（本系统为 '000000'） */
    private String tenantId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private String delFlag;
}
