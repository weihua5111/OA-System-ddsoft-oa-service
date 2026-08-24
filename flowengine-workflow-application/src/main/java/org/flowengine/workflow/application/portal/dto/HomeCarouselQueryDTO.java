package org.flowengine.workflow.application.portal.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 主页轮播图查询请求对象
 *
 * @author ChenWeihua
 * @since 2026-04-02
 */
@Schema(description = "主页轮播图查询请求对象")
public class HomeCarouselQueryDTO {

    private Integer pageNum;
    private Integer pageSize;
    private String name;
    private Integer status;

    public HomeCarouselQueryDTO() {
        this.pageNum = 1;
        this.pageSize = 10;
    }

    public HomeCarouselQueryDTO(Integer pageNum, Integer pageSize, String name, Integer status) {
        this.pageNum = pageNum != null ? pageNum : 1;
        this.pageSize = pageSize != null ? pageSize : 10;
        this.name = name;
        this.status = status;
    }

    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
