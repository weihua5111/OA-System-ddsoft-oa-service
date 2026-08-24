package org.flowengine.community.infrastructure.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.KnowledgeColumnUserPO;

import java.util.List;
import java.util.Map;

/**
 * 知识栏目用户权限 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface KnowledgeColumnUserMapper extends BaseMapper<KnowledgeColumnUserPO> {

    /**
     * 根据栏目ID查询用户列表
     */
    List<Map<String, Object>> selectUsersByColumnId(@Param("columnId") String columnId);

    /**
     * 根据栏目ID删除所有用户权限
     */
    int deleteByColumnId(@Param("columnId") String columnId);

    /**
     * 根据用户ID查询有权限的栏目
     */
    List<String> selectColumnIdsByUserId(@Param("userId") String userId);

    /**
     * 批量插入用户权限
     */
    int batchInsert(@Param("list") List<KnowledgeColumnUserPO> list);

    /**
     * 检查用户是否有栏目权限
     */
    int checkUserPermission(
            @Param("columnId") String columnId,
            @Param("userId") String userId,
            @Param("type") Integer type);
}
