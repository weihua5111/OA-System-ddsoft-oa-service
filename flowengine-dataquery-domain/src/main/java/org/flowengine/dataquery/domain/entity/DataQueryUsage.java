package org.flowengine.dataquery.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 使用者查询次数计数（表 fe_data_query_usage）。
 * 20261116-chenweihua：按「使用者」计数 —— 登录用户按 userId，匿名按 IP，
 * 同一个公开链接被多人访问时互不占用额度。
 */
@Data
@Accessors(chain = true)
public class DataQueryUsage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long queryId;

    /** user / ip */
    private String subjectType;

    /** userId 或 IP */
    private String subjectKey;

    private Integer usedCount;

    /** 是否还有剩余次数：limit<=0 视为不限 */
    public boolean hasRemaining(int limit) {
        return limit <= 0 || (usedCount == null ? 0 : usedCount) < limit;
    }
}
