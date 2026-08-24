package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.AppEntity;

import java.util.List;

/**
 * 应用Mapper
 */
@Mapper
public interface AppMapper extends BaseMapper<AppEntity> {

    /**
     * 根据分类ID查询应用列表
     */
    List<AppEntity> selectByClassifyId(Long classifyId);

    /**
     * 查询所有显示的应用
     */
    List<AppEntity> selectShowList();

    /**
     * 查询所有启用的应用
     */
    List<AppEntity> selectEnabledList();
}
