package org.flowengine.business.domain.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 分页响应基类
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "分页响应")
public class PageVO<T> {

    @Schema(description = "当前页码")
    private Integer pageNo;

    @Schema(description = "每页大小")
    private Integer pageSize;

    @Schema(description = "总记录数")
    private Long total;

    @Schema(description = "总页数")
    private Integer pages;

    @Schema(description = "数据列表")
    private List<T> list;

    public static <T> PageVO<T> of(Integer pageNo, Integer pageSize, Long total, List<T> list) {
        PageVO<T> page = new PageVO<>();
        page.setPageNo(pageNo);
        page.setPageSize(pageSize);
        page.setTotal(total);
        page.setPages((int) Math.ceil((double) total / pageSize));
        page.setList(list);
        return page;
    }
}
