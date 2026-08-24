package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 贡献者信息PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_contributor")
public class MarketContributorPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 贡献者ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 用户ID */
    private String userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String avatar;

    /** 所属模块：wiki-百科/answer-问答 */
    private String module;

    /** 词条贡献数 */
    private Integer wikiCount;

    /** 回答数 */
    private Integer answerCount;

    /** 总编辑数 */
    private Integer totalEdit;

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
