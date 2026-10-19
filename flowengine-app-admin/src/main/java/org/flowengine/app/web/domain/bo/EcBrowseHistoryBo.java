package org.flowengine.app.web.domain.bo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * 浏览历史业务对象
 * <p>分页参数 pageNum/pageNo 两套命名都接受，兼容前端不同调用族。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "浏览历史业务对象")
public class EcBrowseHistoryBo extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @NotBlank(message = "浏览地址不能为空")
    @Size(max = 2000, message = "浏览地址长度不能超过2000个字符")
    @Schema(description = "页面地址")
    private String url;

    @Size(max = 500, message = "页面标题长度不能超过500个字符")
    @Schema(description = "页面标题")
    private String title;

    @Schema(description = "关键字，匹配标题或地址")
    private String keyword;

    @Schema(description = "起始日期 yyyy-MM-dd")
    private String startDate;

    @Schema(description = "结束日期 yyyy-MM-dd")
    private String endDate;

    @Schema(description = "页码")
    private Integer pageNum;

    @Schema(description = "页码（兼容命名）")
    private Integer pageNo;

    @Schema(description = "每页条数")
    private Integer pageSize;
}
