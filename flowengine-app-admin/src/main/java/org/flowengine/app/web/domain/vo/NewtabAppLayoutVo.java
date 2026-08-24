package org.flowengine.app.web.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 应用布局视图对象
 */
@Data
@Schema(description = "应用布局视图对象")
public class NewtabAppLayoutVo implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long userId;

    /**
     * 区域标识
     */
    private String zone;

    /**
     * 布局数据
     */
    private List<Map<String, Object>> layoutData;
}
