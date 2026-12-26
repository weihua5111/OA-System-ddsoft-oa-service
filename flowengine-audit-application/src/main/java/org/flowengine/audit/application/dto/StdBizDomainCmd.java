package org.flowengine.audit.application.dto;

/**
 * 业务领域树新增 / 修改入参。
 */
public record StdBizDomainCmd(
        String code,
        String name,
        String parentId,
        Integer sort,
        String domainOwnerId,
        String domainOwnerName,
        String remark
) {
}
