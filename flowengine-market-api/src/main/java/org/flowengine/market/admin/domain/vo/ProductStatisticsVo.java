package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 产品统计 VO
 * 对应前端 ProductStatistics 类型
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProductStatisticsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 产品总数 */
    private Long total;

    /** 上架数量 */
    private Long onShelf;

    /** 下架数量 */
    private Long offShelf;

    /** 本月新增 */
    private Long recentlyAdded;
}
