package org.flowengine.community.application.oa.dto;

/**
 * 服务专题查询 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ServiceSpecialQueryDTO(
        String keyword,
        String comprehensiveColumnId,
        String comprehensiveType,
        Integer pageNo,
        Integer pageSize
) {
    public ServiceSpecialQueryDTO {
        if (pageNo == null || pageNo < 1) pageNo = 1;
        if (pageSize == null || pageSize < 1) pageSize = 10;
    }
}
