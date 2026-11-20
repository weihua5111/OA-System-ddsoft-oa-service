package org.flowengine.common.monitor.slow;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 页面耗时查询条件（20261118-chenweihua）。
 *
 * <p>与 {@link SlowLogQuery} 同构：默认按 {@code total_ms} 倒序，页面打开即"最慢的页面在最上面"。
 */
@Data
public class PageMetricQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 页面路径关键字（模糊） */
    private String keyword;

    /** 用户关键字（账号或显示名） */
    private String username;

    /** 最小页面总耗时（ms），空表示不限 */
    private Long minMs;

    @org.springframework.format.annotation.DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @org.springframework.format.annotation.DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    private int pageNum = 1;

    private int pageSize = 10;

    /** 分页结果封装 */
    @Data
    public static class Page implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private List<PageMetricRecord> rows;

        private long total;

        private int pageNum;

        private int pageSize;
    }
}
