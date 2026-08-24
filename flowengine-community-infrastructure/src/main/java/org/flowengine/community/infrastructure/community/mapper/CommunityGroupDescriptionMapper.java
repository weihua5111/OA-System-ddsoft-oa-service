package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityGroupDescriptionPO;

/**
 * 社区小组描述 Mapper 接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CommunityGroupDescriptionMapper extends BaseMapper<CommunityGroupDescriptionPO> {

    /**
     * 根据小组ID查询描述
     *
     * @param groupId 小组ID
     * @return 描述信息
     */
    CommunityGroupDescriptionPO selectByGroupId(@Param("groupId") Long groupId);
}
