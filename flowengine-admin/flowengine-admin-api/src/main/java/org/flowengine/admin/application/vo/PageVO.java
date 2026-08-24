package org.flowengine.admin.application.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 分页结果VO
 *
 * @author ChenWeihua
 */
@Data
@Schema(description = "分页结果VO")
public class PageVO<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "数据列表")
    private List<T> list;

    @Schema(description = "总数")
    private Long total;

    @Schema(description = "当前页码")
    private Long pageNum;

    @Schema(description = "每页数量")
    private Long pageSize;

    // 显式 getter/setter 方法（解决 JDK 25 下 Lombok @Data 生成的 getter 返回类型异常问题）
    public List<T> getList() { return list; }
    public void setList(List<T> list) { this.list = list; }
    
    public Long getTotal() { return total; }
    public void setTotal(Long total) { this.total = total; }
    
    public Long getPageNum() { return pageNum; }
    public void setPageNum(Long pageNum) { this.pageNum = pageNum; }
    
    public Long getPageSize() { return pageSize; }
    public void setPageSize(Long pageSize) { this.pageSize = pageSize; }

    public static <T> PageVO<T> of(List<T> list, Long total, Long pageNum, Long pageSize) {
        PageVO<T> vo = new PageVO<>();
        vo.setList(list);
        vo.setTotal(total);
        vo.setPageNum(pageNum);
        vo.setPageSize(pageSize);
        return vo;
    }
}