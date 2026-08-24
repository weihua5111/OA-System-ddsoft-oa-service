package org.flowengine.community.infrastructure.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.KnowledgeClassUserPO;

import java.util.List;
import java.util.Map;

/**
 * 知识分类用户权限 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface KnowledgeClassUserMapper extends BaseMapper<KnowledgeClassUserPO> {

    /**
     * 根据分类ID查询用户列表
     */
    List<Map<String, Object>> selectUsersByClassId(@Param("classId") String classId);

    /**
     * 根据分类ID删除所有用户权限
     */
    int deleteByClassId(@Param("classId") String classId);

    /**
     * 根据用户ID查询有权限的分类
     */
    List<String> selectClassIdsByUserId(@Param("userId") String userId);

    /**
     * 批量插入用户权限
     */
    int batchInsert(@Param("list") List<KnowledgeClassUserPO> list);

    /**
     * 检查用户是否有分类权限
     */
    int checkUserPermission(
            @Param("classId") String classId,
            @Param("userId") String userId,
            @Param("type") Integer type);
}
