package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 分页结果 VO
 *
 * @author 陈伟华
 */
@Data
public class PageResultVo<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 记录列表
     */
    private List<T> records;

    /**
     * 总记录数
     */
    private Long total;

    /**
     * 每页显示条数
     */
    private Long pageSize;

    /**
     * 当前页
     */
    private Long pageNum;

    /**
     * 总页数
     */
    private Long pages;

    public PageResultVo() {
    }

    public PageResultVo(List<T> records, Long total) {
        this.records = records;
        this.total = total;
    }
}
