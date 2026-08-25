package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 排行榜信息PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_ranking")
public class MarketRankingPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 排行榜ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 所属模块：book-图书/wiki-百科/answer-问答/contributor-贡献者 */
    private String module;

    /** 排行类型：book/wiki/answer/contributor */
    private String type;

    /** 目标对象ID */
    private String targetId;

    /** 目标对象名称 */
    private String targetName;

    /** 排行数值（阅读数/下载数/贡献值等） */
    private Integer rankValue;

    /** 统计周期：all-总排行/week-本周/month-本月 */
    private String period;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标记 */
    @TableLogic
    private Integer delFlag;
}
