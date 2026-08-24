package org.flowengine.home.domain.model.home.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.entity.FeHomePanelPO;

import java.util.List;

/**
 * 20260328-陈伟华-首页面板 Mapper接口
 */
@Mapper
public interface FeHomePanelMapper extends BaseMapper<FeHomePanelPO> {

    /**
     * 20260328-陈伟华-查询用户面板列表
     */
    List<FeHomePanelPO> selectByUserId(@Param("userId") String userId);

    /**
     * 20260328-陈伟华-查询默认面板
     */
    FeHomePanelPO selectDefaultPanel();

    /**
     * 20260328-陈伟华-根据面板代码查询
     */
    FeHomePanelPO selectByPanelCode(@Param("panelCode") String panelCode, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-插入面板配置
     */
    int insertPanel(FeHomePanelPO panel);

    /**
     * 20260328-陈伟华-更新面板配置
     */
    int updatePanel(FeHomePanelPO panel);

    /**
     * 20260328-陈伟华-删除面板
     */
    int deletePanel(@Param("id") Long id, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-设置默认面板
     */
    int setDefaultPanel(@Param("id") Long id, @Param("userId") String userId);
}
