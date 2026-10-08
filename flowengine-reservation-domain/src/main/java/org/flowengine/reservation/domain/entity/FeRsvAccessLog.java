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
 * 门禁 / 道口核验记录。
 * 20261007-chenweihua：P5，对应功能方案 §8.2.35 与表 fe_rsv_access_log。
 *
 * <p>放行与拒绝<b>全量留痕</b>：拒绝记录是风控（重复扫码、黑名单、串门禁）与
 * 「紧急疏散导出在场清单」的数据基础，只记放行等于丢掉一半证据链。
 * reason 必填可读中文短语，核验端直接展示。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_access_log")
public class FeRsvAccessLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long credentialId;
    private Long orderId;

    /** qrcode / idcard / manual */
    private String verifyMode;

    private Long gateId;
    private Long applicantId;

    /** employee / external */
    private String applicantType;

    /** allow / reject */
    private String result;

    /** 拒绝原因：expired/revoked/blacklist/wrong_gate/reused */
    private String reason;
    private LocalDateTime verifyTime;

    /** 核验终端 IP（风控用） */
    private String deviceIp;
}
