package org.flowengine.home.domain.model.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.entity.FeHomePanelPO;

import java.util.List;

/**
 * 首页面板 Mapper
 */
@Mapper
public interface FeHomePanelMapper {

    List<FeHomePanelPO> selectByUserId(@Param("userId") String userId);

    FeHomePanelPO selectDefaultPanel();

    FeHomePanelPO selectByPanelCode(@Param("panelCode") String panelCode, @Param("userId") String userId);

    int insertPanel(FeHomePanelPO panel);

    int updatePanel(FeHomePanelPO panel);

    int deletePanel(@Param("panelId") Long panelId, @Param("userId") String userId);

    int setDefaultPanel(@Param("panelId") Long panelId, @Param("userId") String userId);
}
