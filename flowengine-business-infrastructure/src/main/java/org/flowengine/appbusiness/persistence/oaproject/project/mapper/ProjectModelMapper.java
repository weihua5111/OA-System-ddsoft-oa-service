package org.flowengine.appbusiness.persistence.oaproject.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oaproject.project.po.ProjectModelPO;
import org.flowengine.appbusiness.persistence.oaproject.project.po.ProjectModelDetailPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 项目模板Mapper
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Repository
public interface ProjectModelMapper extends BaseMapper<ProjectModelPO> {

    /**
     * 查询模板列表
     */
    List<ProjectModelPO> selectModelList(@Param("model") ProjectModelPO model);

    /**
     * 查询模板详情
     */
    ProjectModelPO selectModelById(@Param("id") Long id);

    /**
     * 查询模板明细列表
     */
    List<ProjectModelDetailPO> selectModelDetailList(@Param("modelId") Long modelId);

    /**
     * 插入模板
     */
    int insertModel(@Param("model") ProjectModelPO model);

    /**
     * 更新模板
     */
    int updateModel(@Param("model") ProjectModelPO model);

    /**
     * 删除模板
     */
    int deleteModel(@Param("id") Long id);

    /**
     * 批量插入模板明细
     */
    int insertModelDetailBatch(@Param("list") List<ProjectModelDetailPO> list);

    /**
     * 删除模板明细
     */
    int deleteModelDetailByModelId(@Param("modelId") Long modelId);
}
