package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityGroupLabelPO;

import java.util.List;

/**
 * 社区小组标签 Mapper 接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CommunityGroupLabelMapper extends BaseMapper<CommunityGroupLabelPO> {

    /**
     * 查询小组的所有标签
     *
     * @param groupId 小组ID
     * @return 标签列表
     */
    List<CommunityGroupLabelPO> selectByGroupId(@Param("groupId") Long groupId);

    /**
     * 批量插入标签
     *
     * @param labels 标签列表
     */
    void insertBatch(@Param("labels") List<CommunityGroupLabelPO> labels);

    /**
     * 更新标签关联文章数量
     *
     * @param labelId 标签ID
     */
    void updateArticleCount(@Param("labelId") Long labelId);
}
