package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 公告信息PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_notice")
public class MarketNoticePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 公告ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 公告标题 */
    private String title;

    /** 公告内容 */
    private String content;

    /** 公告类型：system-系统公告/policy-政策通知/guide-操作指南 */
    private String type;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 状态：published-已发布/draft-草稿 */
    private String status;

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
