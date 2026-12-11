package org.flowengine.reservation.domain.valueobject;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;

/**
 * 签到取证凭据（值对象）。
 * 签到方式决定服务端如何取证：qrcode/code 走凭证核验，location 走围栏判断，
 * manual 需人工代签留痕。本对象把「按方式校验证据齐备」与「定位文本派生」
 * 两条纯规则收在一处，应用层只负责取登录态、查凭证与落库。
 *
 * @param mode      签到方式 qrcode/code/location/manual，空白按 qrcode 校验
 * @param qrToken   扫码得到的令牌，qrcode/code 模式必填
 * @param lat       纬度，定位签到必填
 * @param lng       经度，定位签到必填
 * @param location  原始定位信息 JSON（精度、来源等），可空
 * @param photoOssId 现场照片，人工代签时用于留证
 */
public record CheckinEvidence(String mode, String qrToken, Double lat, Double lng,
                              String location, Long photoOssId) {

    /**
     * 按签到方式分校验证据。异常文案原样透出到前端，逐字不可改。
     */
    public void validate() {
        switch (StringUtils.isBlank(mode) ? "qrcode" : mode) {
            case "qrcode", "code" -> {
                if (StringUtils.isBlank(qrToken)) {
                    // 扫码/核销码签到没有令牌就等于没有取证，直接放行会让「签到」变成随便点一下
                    throw new ServiceException("请出示有效凭证后再签到");
                }
            }
            case "location" -> {
                if (lat == null || lng == null) {
                    throw new ServiceException("定位签到需要提供位置信息");
                }
                if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
                    throw new ServiceException("位置信息不合法，请检查定位权限");
                }
            }
            case "manual" -> {
                if (photoOssId == null && StringUtils.isBlank(location)) {
                    throw new ServiceException("人工代签必须上传现场照片或填写说明");
                }
            }
            default -> throw new ServiceException("不支持的签到方式：" + mode);
        }
    }

    /**
     * 派生落库的定位文本。
     * 坐标齐备时单独存一份结构化文本：围栏判定与轨迹回放都要读它，
     * 埋在原始 JSON 里会让每次判定都要先解析一次；缺坐标时退回原始定位信息。
     */
    public String locationText() {
        if (lat == null || lng == null) {
            return location;
        }
        return "{\"lat\":" + lat + ",\"lng\":" + lng + "}";
    }
}