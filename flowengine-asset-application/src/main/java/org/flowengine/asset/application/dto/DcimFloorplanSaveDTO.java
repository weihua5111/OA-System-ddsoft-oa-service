package org.flowengine.asset.application.dto;

/** DCIM 机房图纸保存入参；docJson 为前端图纸文档 JSON，服务端只做长度与格式基线校验。 */
public record DcimFloorplanSaveDTO(String drawingName, String siteName, String docJson, Integer revision) {
}
