package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.community.dto.CollectedWorksQueryDTO;
import org.flowengine.admin.application.community.vo.CollectedWorksVO;
import org.flowengine.admin.domain.model.community.entity.CollectedWorksEntity;

/**
 * 作品集Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface CollectedWorksMapper extends BaseMapper<CollectedWorksEntity> {

    /**
     * 分页查询作品集列表
     */
    IPage<CollectedWorksVO> selectCollectedWorksPage(Page<CollectedWorksVO> page, @Param("dto") CollectedWorksQueryDTO dto);

    /**
     * 查询我的作品集列表
     */
    IPage<CollectedWorksVO> selectMyCollectedWorksPage(Page<CollectedWorksVO> page, @Param("userId") Long userId, @Param("dto") CollectedWorksQueryDTO dto);
}
