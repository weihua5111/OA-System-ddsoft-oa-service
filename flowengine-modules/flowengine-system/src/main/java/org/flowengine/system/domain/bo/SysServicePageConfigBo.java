package org.flowengine.system.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.system.domain.SysServicePageConfig;

import java.io.Serial;

/**
 * 服务页配置 BO。
 *
 * <p>只接收前端 /wecom/edit 提交的页面级配置数据。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = SysServicePageConfig.class, reverseConvertGenerate = false)
public class SysServicePageConfigBo extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Size(max = 64, message = "配置主键长度不能超过64个字符")
    private String id;

    @NotBlank(message = "页面标识不能为空")
    @Size(max = 64, message = "页面标识长度不能超过64个字符")
    private String pageKey;

    @NotBlank(message = "页面名称不能为空")
    @Size(max = 100, message = "页面名称长度不能超过100个字符")
    private String pageName;

    @NotBlank(message = "配置内容不能为空")
    private String configJson;

    @Size(max = 500, message = "备注长度不能超过500个字符")
    private String remark;
}
