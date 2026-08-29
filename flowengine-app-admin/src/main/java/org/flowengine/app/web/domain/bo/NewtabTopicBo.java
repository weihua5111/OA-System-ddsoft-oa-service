package org.flowengine.app.web.domain.bo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 新标签页专题业务对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "新标签页专题业务对象")
public class NewtabTopicBo extends BaseEntity {

    private static final long serialVersionUID = 1L;

    private Long id;

    @NotBlank(message = "专题名称不能为空")
    @Size(max = 100, message = "专题名称长度不能超过100个字符")
    private String name;

    private String cover;

    private String description;

    private Integer sort;

    private List<Long> effectiveUser;
    private List<Long> effectiveDept;
    private List<Long> effectiveRole;

    private String remark;
    private Integer pageNum;
    private Integer pageSize;
}
