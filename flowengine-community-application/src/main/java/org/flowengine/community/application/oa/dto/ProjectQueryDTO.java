package org.flowengine.community.application.oa.dto;

/**
 * 项目查询DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ProjectQueryDTO(
    String keyword,
    String status,
    String type,
    String leaderId,
    String beginDateFrom,
    String beginDateTo,
    int pageNo,
    int pageSize
) {
    public ProjectQueryDTO {
        if (pageNo < 1) pageNo = 1;
        if (pageSize < 1) pageSize = 20;
        if (pageSize > 100) pageSize = 100;
    }
}
