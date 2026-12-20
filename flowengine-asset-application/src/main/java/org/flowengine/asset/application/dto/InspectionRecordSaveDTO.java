package org.flowengine.asset.application.dto;

/** 点检执行记录；定位与照片留痕，异常结果可追溯；record 只做入参，不带业务行为。 */
public record InspectionRecordSaveDTO(String taskId, String readings, String photoFileIds, String latitude, String longitude, String result, String abnormalDesc, String remark) {
}
