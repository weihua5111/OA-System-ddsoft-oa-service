package org.flowengine.app.web.domain.bo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;

/**
 * 应用布局业务对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "应用布局业务对象")
public class NewtabAppLayoutBo extends BaseEntity {

    private static final long serialVersionUID = 1L;

    private Long userId;

    /**
     * 区域标识: app/dock/sidebar-top/sidebar-bottom/topbar-left/topbar-right
     */
    @NotBlank(message = "区域标识不能为空")
    private String zone;

    /**
     * 布局数据
     */
    private List<Map<String, Object>> layoutData;

    /**
     * 批量更新数据
     */
    private Map<String, List<Map<String, Object>>> allZones;
}
