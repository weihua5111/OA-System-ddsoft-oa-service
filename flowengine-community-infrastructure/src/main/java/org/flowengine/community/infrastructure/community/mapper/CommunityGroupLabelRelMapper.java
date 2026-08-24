package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityGroupLabelRelPO;

import java.util.List;

/**
 * 社区小组标签关联 Mapper 接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CommunityGroupLabelRelMapper extends BaseMapper<CommunityGroupLabelRelPO> {

    /**
     * 根据文章ID查询关联的标签
     *
     * @param articleId 文章ID
     * @return 标签关联列表
     */
    List<CommunityGroupLabelRelPO> selectByArticleId(@Param("articleId") Long articleId);

    /**
     * 根据小组ID查询关联的标签
     *
     * @param groupId 小组ID
     * @return 标签关联列表
     */
    List<CommunityGroupLabelRelPO> selectByGroupId(@Param("groupId") Long groupId);

    /**
     * 删除文章的所有标签关联
     *
     * @param articleId 文章ID
     */
    void deleteByArticleId(@Param("articleId") Long articleId);

    /**
     * 批量插入标签关联
     *
     * @param rels 关联列表
     */
    void insertBatch(@Param("rels") List<CommunityGroupLabelRelPO> rels);
}
