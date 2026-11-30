package org.flowengine.formtabledocument.infrastructure.formtabledocument.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableUserPO;

import java.util.List;
import java.util.Map;

/**
 * 表格用户权限Mapper接口
 */
@Mapper
public interface FeFormTableUserMapper extends BaseMapper<FeFormTableUserPO> {

    /**
     * 查询文档的所有用户权限
     */
    List<Map<String, Object>> selectByDocId(@Param("docId") Long docId);

    /**
     * 查询用户的所有文档权限
     */
    List<Map<String, Object>> selectByUserId(@Param("userId") String userId);

    /**
     * 查询用户对指定文档的权限
     */
    Map<String, Object> selectUserDocPermission(@Param("docId") Long docId, @Param("userId") String userId);

    /**
     * 插入用户权限
     */
    int insertUserPermission(FeFormTableUserPO userPermission);

    /**
     * 批量插入用户权限
     */
    int batchInsertUserPermissions(@Param("list") List<FeFormTableUserPO> list);

    /**
     * 更新用户编辑权限
     */
    int updateEditPermission(@Param("id") Long id, @Param("editPermission") String editPermission);

    /**
     * 更新用户只读权限
     */
    int updateReadPermission(@Param("id") Long id, @Param("readPermission") String readPermission);

    /**
     * 删除用户权限
     */
    int deleteUserPermission(@Param("docId") Long docId, @Param("userId") String userId);

    /**
     * 删除文档的所有用户权限
     */
    int deleteDocUsers(@Param("docId") Long docId);
}
