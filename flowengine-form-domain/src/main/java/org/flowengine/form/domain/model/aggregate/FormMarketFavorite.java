package org.flowengine.form.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 表单市场收藏聚合根
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_form_market_favorite")
public class FormMarketFavorite implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 市场ID */
    private Long marketId;

    /** 用户ID */
    private Long userId;

    private String createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}
