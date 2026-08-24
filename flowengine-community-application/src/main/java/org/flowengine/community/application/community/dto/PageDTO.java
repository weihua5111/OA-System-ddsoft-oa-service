package org.flowengine.community.application.community.dto;

import lombok.Data;

/**
 * 小组基础分页 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class PageDTO {

    /**
     * 页码
     */
    private Integer pageNo = 1;

    /**
     * 每页大小
     */
    private Integer pageSize = 20;
}
