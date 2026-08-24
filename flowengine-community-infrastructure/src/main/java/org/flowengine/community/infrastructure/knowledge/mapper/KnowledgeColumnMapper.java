package org.flowengine.community.infrastructure.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.KnowledgeColumnPO;

import java.util.List;
import java.util.Map;

/**
 * 知识栏目 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface KnowledgeColumnMapper extends BaseMapper<KnowledgeColumnPO> {

    /**
     * 分页查询栏目列表
     */
    List<Map<String, Object>> selectColumnList(
            @Param("keyword") String keyword,
            @Param("moduleId") String moduleId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计栏目数量
     */
    int selectColumnCount(
            @Param("keyword") String keyword,
            @Param("moduleId") String moduleId);

    /**
     * 获取栏目详情
     */
    Map<String, Object> selectColumnDetail(@Param("id") String id);

    /**
     * 获取栏目详情（带用户权限）
     */
    Map<String, Object> selectColumnDetailWithUsers(@Param("id") String id);

    /**
     * 根据模块ID查询所有栏目
     */
    List<Map<String, Object>> selectColumnsByModuleId(@Param("moduleId") String moduleId);

    /**
     * 删除栏目（软删除）
     */
    int deleteColumn(
            @Param("id") String id,
            @Param("updateBy") String updateBy);

    /**
     * 批量删除栏目（软删除）
     */
    int deleteColumns(
            @Param("ids") List<String> ids,
            @Param("updateBy") String updateBy);
}
