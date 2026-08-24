package org.flowengine.workflow.application.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 主页轮播图列表响应对象。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HomeCarouselListRespDTO {

    private List<HomeCarouselDTO> list;
    private Long total;
    private Integer pageNum;
    private Integer pageSize;
}
