package org.flowengine.workflow.application.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 主页轮播图保存请求对象。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HomeCarouselSaveDTO {

    private Long id;
    private String name;
    private Integer carouselStyle;
    private Integer gridColumns;
    private Integer autoPlay;
    private Integer displayTime;
    private Integer transitionSpeed;
    private String img;
    private Integer status;
    private String remark;
    private String widthAdaptation;
    private Integer selectedMenuOne;
    private Integer selectedMenuTwo;
    private String selectedMenuOneList;
    private String selectedMenuTwoList;
    private String selectedApp;
    private Integer squareStyle;
    private String informationColumnId;
    private String broadcastColumnId;
    private String menuLayout;
    private Integer selectedStyle;
}
