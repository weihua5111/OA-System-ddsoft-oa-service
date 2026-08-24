package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPanelPO;

import java.util.List;

/**
 * OA项目看板面板Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaProjectPanelMapper extends BaseMapper<FeOaProjectPanelPO> {

    /**
     * 根据项目ID查询面板列表
     */
    List<FeOaProjectPanelPO> selectByProjectId(@Param("projectId") String projectId);

    /**
     * 根据项目ID和面板类型查询
     */
    List<FeOaProjectPanelPO> selectByProjectIdAndType(@Param("projectId") String projectId, @Param("panelType") String panelType);

    /**
     * 查询项目默认面板
     */
    FeOaProjectPanelPO selectDefaultPanel(@Param("projectId") String projectId);

    /**
     * 取消项目默认面板
     */
    int clearDefaultPanels(@Param("projectId") String projectId);
}
