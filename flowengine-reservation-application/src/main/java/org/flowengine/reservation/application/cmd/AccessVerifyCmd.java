package org.flowengine.reservation.application.cmd;

import lombok.Data;

/**
 * 门禁核验入参。
 * 20261007-chenweihua：P0 §1.4 冻结字段——{token?, dynamicToken?, idNo?, gateId, verifyMode, deviceIp}。
 * 核验终端（门禁设备/闸机面板）免登录调用，凭 token 定位凭证。
 */
@Data
public class AccessVerifyCmd {

    /** 静态可撤销令牌（核销码） */
    private String token;

    /** 动态令牌（动态二维码） */
    private String dynamicToken;

    /** 证件号（verifyMode=idcard 时使用，本期仅留痕，不参与匹配） */
    private String idNo;

    private Long gateId;

    /** qrcode / idcard / manual */
    private String verifyMode;

    /** 核验终端 IP（风控留痕） */
    private String deviceIp;

    /**
     * 是否只留痕不核销。
     *
     * <p>出场核销用：入场时一次性凭证已核销成used，出场要确认的是「这个人确实是从
     * 这个闸机出去的」，而不是再核销一次。走默认核销路径会被
     * {@code rejectReason} 判成 reused 而拒绝出场——访客进得去出不来。
     */
    private Boolean traceOnly = false;
}
