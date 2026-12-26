package org.flowengine.audit.application.dto;

/** 互斥岗位/权限对入参。 */
public record PairCmd(
        String id,
        String pairType,
        String roleA,
        String roleB,
        String privA,
        String privB,
        String description,
        Integer sort) {
}
