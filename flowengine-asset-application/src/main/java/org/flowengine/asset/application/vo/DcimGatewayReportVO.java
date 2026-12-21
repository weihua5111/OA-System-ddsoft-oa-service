package org.flowengine.asset.application.vo;

/** 北向测点上报结果：CREATED 新增 / UPDATED 更新。 */
public record DcimGatewayReportVO(Long pointId, String pointName, String source, String result) {
}
