package org.flowengine.admin.application.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 价格统计 VO
 */
@Data
@Schema(description = "价格统计信息")
public class PriceStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "价格总数")
    private Long total;

    @Schema(description = "上线数量")
    private Long online;

    @Schema(description = "下线数量")
    private Long offline;

    public static PriceStatisticsVO of(long total, long online, long offline) {
        PriceStatisticsVO vo = new PriceStatisticsVO();
        vo.setTotal(total);
        vo.setOnline(online);
        vo.setOffline(offline);
        return vo;
    }
}
