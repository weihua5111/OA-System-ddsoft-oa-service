package org.flowengine.asset.application.dto;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record ItsSlaPolicySaveDTO(String policyName, String priority, String site, String bizLine, Integer responseMin, Integer resolveMin, Integer escalateMin, String escalateTo, String status) {
}
