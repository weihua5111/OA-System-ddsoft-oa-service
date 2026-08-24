package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.TestpaperTemplatePO;

import java.util.List;

/**
 * 试卷模板Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface TestpaperTemplateMapper extends BaseMapper<TestpaperTemplatePO> {

    /**
     * 分页查询模板列表
     */
    List<TestpaperTemplatePO> selectTemplateList(
        @Param("keyword") String keyword,
        @Param("type") Integer type,
        @Param("status") Integer status,
        @Param("offset") int offset,
        @Param("limit") int limit);

    /**
     * 统计模板数量
     */
    int selectTemplateCount(
        @Param("keyword") String keyword,
        @Param("type") Integer type,
        @Param("status") Integer status);

    /**
     * 查询模板详情
     */
    TestpaperTemplatePO selectTemplateDetail(@Param("id") Long id);

    /**
     * 检查模板代码是否存在
     */
    int countByCode(@Param("code") String code, @Param("excludeId") Long excludeId);

    /**
     * 发布模板
     */
    int publish(@Param("id") Long id, @Param("updateBy") String updateBy);

    /**
     * 取消发布模板
     */
    int unpublish(@Param("id") Long id, @Param("updateBy") String updateBy);
}
