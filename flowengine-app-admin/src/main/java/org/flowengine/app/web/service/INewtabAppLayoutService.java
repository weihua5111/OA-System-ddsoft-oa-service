package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.NewtabAppLayoutBo;
import org.flowengine.app.web.domain.entity.NewtabAppLayout;
import org.flowengine.app.web.domain.vo.NewtabAppLayoutAllVo;
import org.flowengine.app.web.domain.vo.NewtabAppLayoutVo;
import com.baomidou.mybatisplus.spring.service.IService;
import java.util.List;
import java.util.Map;

/**
 * 新标签页应用布局Service接口
 */
public interface INewtabAppLayoutService extends IService<NewtabAppLayout> {

    /**
     * 获取用户所有区域的布局
     */
    NewtabAppLayoutAllVo getAllLayout(Long userId);

    /**
     * 更新指定区域的布局
     */
    boolean updateZoneLayout(Long userId, String zone, List<Map<String, Object>> layoutData);

    /**
     * 批量更新所有区域布局
     */
    boolean updateAllLayout(Long userId, Map<String, List<Map<String, Object>>> allZones);

    /**
     * 清空指定区域布局
     */
    boolean clearZoneLayout(Long userId, String zone);

    /**
     * 清空用户所有布局
     */
    boolean clearAllLayout(Long userId);

    /**
     * 获取指定区域布局
     */
    NewtabAppLayoutVo getZoneLayout(Long userId, String zone);
}
