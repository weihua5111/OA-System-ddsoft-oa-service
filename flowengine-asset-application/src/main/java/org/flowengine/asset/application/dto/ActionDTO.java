package org.flowengine.asset.application.dto;

/** 状态机动作入参；revision 为空时取库内当前值；record 只做入参，不带业务行为。 */
public record ActionDTO(String reason, Integer revision) {
}
