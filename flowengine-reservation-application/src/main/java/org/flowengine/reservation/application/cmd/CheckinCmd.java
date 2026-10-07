package org.flowengine.reservation.application.cmd;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * 签到入参。
 * 20261007-chenweihua：P3-19。checkinType 决定服务端如何取证：
 * qrcode/code 走凭证核验，location 走围栏判断，manual 需人工代签留痕。
 *
 * <p>字段名与手册 §1.4 对齐（orderId/mode/qrToken/lat/lng）。mode 是 checkinType 的别名；
 * lat/lng 单独收而不是要求前端拼 JSON 字符串——拼字符串最容易出现
 * 「经度纬度写反」且完全无法在接口层校验，而分开收能在解析阶段就发现越界。
 *
 * @param orderId     订单主键
 * @param checkinType qrcode/code/location/manual，兼容 mode
 * @param qrToken     扫码得到的动态令牌，qrcode/code 模式必填
 * @param lat         纬度，定位签到必填
 * @param lng         经度，定位签到必填
 * @param location    原始定位信息 JSON（精度、来源等），可空
 * @param photoOssId  现场照片，人工代签时用于留证
 */
public record CheckinCmd(
    Long orderId,
    @JsonAlias("mode") String checkinType,
    String qrToken,
    Double lat,
    Double lng,
    String location,
    Long photoOssId
) {
}
