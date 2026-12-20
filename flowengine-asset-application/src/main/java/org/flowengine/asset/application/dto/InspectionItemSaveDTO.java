package org.flowengine.asset.application.dto;

/** 点检项定义；挂在计划下，上下限以字符串存避免数值口径丢失；record 只做入参，不带业务行为。 */
public record InspectionItemSaveDTO(String planId, String itemName, String standardValue, String lowerLimit, String upperLimit, String unit, String sortOrder) {
}
