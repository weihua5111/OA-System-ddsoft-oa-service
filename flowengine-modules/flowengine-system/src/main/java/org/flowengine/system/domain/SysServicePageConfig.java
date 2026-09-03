package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * 服务页配置实体。
 *
 * <p>当前版本采用"单份配置内容"的最简模型：</p>
 * <ul>
 *   <li>configJson：保存前端 /wecom/edit 的完整页面配置；</li>
 *   <li>保存即生效。</li>
 * </ul>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_service_page_config")
public class SysServicePageConfig extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 页面唯一标识，如 wecom-service-page */
    private String pageKey;

    /** 页面名称，用于后台展示 */
    private String pageName;

    /** 页面完整配置 JSON，保存后立即生效 */
    private String configJson;

    private String remark;
}
