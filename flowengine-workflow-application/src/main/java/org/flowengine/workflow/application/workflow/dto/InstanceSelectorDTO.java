package org.flowengine.workflow.application.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 实例选择器数据DTO
 * 用于流程实例选择器组件的数据返回
 *
 * <p>2026-12-13 AD-002 第十六批：原 {@code @AutoMapper(target = InstInfoPO.class)}
 * 生成的 PO↔DTO 转换器经全仓引用闭包取证零消费方（调用方均为手工构造/setter，
 * 无任何 ConverterRegistry/ConvertServicesHelper 按类型转换入口），随收口删除，
 * 本 DTO 自此不再引用 infrastructure 类型。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstanceSelectorDTO {
    private String instId;
    private String name;
    private String processName;
    private String sn;
    private String starter;
    private String starterName;
    private String startTime;
    private String currentStepName;
    private Integer status;
    private String statusName;
    private String urgency;
    private String urgencyName;
    private String businessType;
    private String businessKey;
}