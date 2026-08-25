package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用信息PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_app")
public class MarketAppPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 应用ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 应用名称 */
    private String appName;

    /** 应用描述 */
    private String appDesc;

    /** 应用图标 */
    private String appIcon;

    /** 应用分类ID */
    private String categoryId;

    /** 应用URL */
    private String appUrl;

    /** 应用类型 */
    private String appType;

    /** 版本号 */
    private String version;

    /** 下载次数 */
    private Integer downloadCount;

    /** 评分 */
    private Integer rating;

    /** 状态 */
    private String status;

    /** 创建用户ID */
    private String createUser;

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
