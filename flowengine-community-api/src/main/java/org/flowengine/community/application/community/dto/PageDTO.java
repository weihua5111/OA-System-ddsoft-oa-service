package org.flowengine.community.application.community.dto;

import lombok.Data;

/**
 * 基础分页 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class PageDTO {

    private Integer pageNo = 1;
    private Integer pageSize = 20;
}