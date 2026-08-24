package org.flowengine.app.web.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 应用布局完整视图对象（包含所有区域）
 */
@Data
@Schema(description = "应用布局完整视图对象")
public class NewtabAppLayoutAllVo implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<Map<String, Object>> app;
    private List<Map<String, Object>> dock;
    private List<Map<String, Object>> sidebarTop;
    private List<Map<String, Object>> sidebarBottom;
    private List<Map<String, Object>> topbarLeft;
    private List<Map<String, Object>> topbarRight;
}
