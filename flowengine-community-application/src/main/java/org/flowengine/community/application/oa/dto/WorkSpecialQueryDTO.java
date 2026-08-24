package org.flowengine.community.application.oa.dto;

/**
 * 办事专题查询 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record WorkSpecialQueryDTO(
        String keyword,
        String columnId,
        String type,
        Integer pageNo,
        Integer pageSize
) {
    public WorkSpecialQueryDTO {
        if (pageNo == null || pageNo < 1) pageNo = 1;
        if (pageSize == null || pageSize < 1) pageSize = 10;
    }
}
