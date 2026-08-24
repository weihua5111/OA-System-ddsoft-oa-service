package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.community.entity.MicroblogForwardEntity;

/**
 * 微博转发Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface MicroblogForwardMapper extends BaseMapper<MicroblogForwardEntity> {

    /**
     * 统计转发数量
     */
    Integer selectCountByOriginalId(@Param("originalId") Long originalId);
}
