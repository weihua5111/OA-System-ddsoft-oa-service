package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261216-chenweihua-fe_studio_template 持久化对象。
 *
 * <p>不声明 tenantId：全局租户插件会为未豁免表自动补查询条件与 INSERT 列值
 * （见 PlusTenantLineHandler），实体里再声明一次反而会与拦截器抢列。</p>
 */
@Data
@Accessors(chain = true)
@TableName("fe_studio_template")
public class StudioTemplatePO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 模板名称 */
    private String name;

    /** 模板范围：page / component */
    private String scope;

    /** 描述 */
    private String description;

    /** 封面图地址 */
    private String cover;

    /** 模板内容 JSON 原文 */
    private String content;

    /** 来源：local / market */
    private String source;

    /** 市场商品 ID */
    private String itemId;

    /** 版本 */
    private String version;

    /** 市场最新版本 */
    private String latestVersion;

    /** 状态：active / off */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
