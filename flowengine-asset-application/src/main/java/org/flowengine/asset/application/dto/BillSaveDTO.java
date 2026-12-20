package org.flowengine.asset.application.dto;

/** 单据新建入参；编号留空时服务端生成；record 只做入参，不带业务行为。 */
public record BillSaveDTO(String billNo, String billType, String title, String applicantId, String applicantName, String deptId, String deptName, String reason, String expectedDate, String remark, java.util.List<BillItemDTO> items) {
}
