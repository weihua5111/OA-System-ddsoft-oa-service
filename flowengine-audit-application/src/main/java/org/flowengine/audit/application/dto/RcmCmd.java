package org.flowengine.audit.application.dto;

/**
 * RCM 新建入参。
 */
public record RcmCmd(Integer rcmYear, String name, String orgId, String orgName, String remark) {
}