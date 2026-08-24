package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.community.vo.CollectedWorksItemVO;
import org.flowengine.admin.domain.model.community.entity.CollectedWorksItemEntity;

/**
 * 作品集作品项Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface CollectedWorksItemMapper extends BaseMapper<CollectedWorksItemEntity> {

    /**
     * 分页查询作品列表
     */
    IPage<CollectedWorksItemVO> selectItemPage(Page<CollectedWorksItemVO> page, @Param("worksId") Long worksId);

    /**
     * 获取作品总数
     */
    Integer selectWordCountByWorksId(@Param("worksId") Long worksId);
}
