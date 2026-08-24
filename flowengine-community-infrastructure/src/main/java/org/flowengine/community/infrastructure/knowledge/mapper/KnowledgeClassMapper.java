package org.flowengine.community.infrastructure.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.KnowledgeClassPO;

import java.util.List;
import java.util.Map;

/**
 * 知识分类 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface KnowledgeClassMapper extends BaseMapper<KnowledgeClassPO> {

    /**
     * 分页查询分类列表
     */
    List<Map<String, Object>> selectClassList(
            @Param("keyword") String keyword,
            @Param("columnId") String columnId,
            @Param("moduleId") String moduleId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计分类数量
     */
    int selectClassCount(
            @Param("keyword") String keyword,
            @Param("columnId") String columnId,
            @Param("moduleId") String moduleId);

    /**
     * 获取分类详情
     */
    Map<String, Object> selectClassDetail(@Param("id") String id);

    /**
     * 获取分类详情（带用户权限）
     */
    Map<String, Object> selectClassDetailWithUsers(@Param("id") String id);

    /**
     * 根据栏目ID查询所有分类
     */
    List<Map<String, Object>> selectClassesByColumnId(@Param("columnId") String columnId);

    /**
     * 删除分类（软删除）
     */
    int deleteClass(
            @Param("id") String id,
            @Param("updateBy") String updateBy);

    /**
     * 批量删除分类（软删除）
     */
    int deleteClasses(
            @Param("ids") List<String> ids,
            @Param("updateBy") String updateBy);
}
