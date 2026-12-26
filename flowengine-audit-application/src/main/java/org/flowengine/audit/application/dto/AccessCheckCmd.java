package org.flowengine.audit.application.dto;

/**
 * 越范围校验入参：授权 ID + 本次请求的资源范围编码。
 */
public record AccessCheckCmd(String accessId, String scope) {
}
