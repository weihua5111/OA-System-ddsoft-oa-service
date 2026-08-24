package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.entity.OssAccessUrl;

/**
 * 文件访问 URL Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface OssAccessUrlMapper extends BaseMapper<OssAccessUrl> {

    @Select("""
        SELECT id, file_id, access_type, access_url, expired_time,
               create_by, create_time, del_flag
        FROM sys_oss_access_url
        WHERE del_flag = 0 AND file_id = #{fileId} AND access_type = #{accessType}
        ORDER BY create_time DESC
        LIMIT 1
        """)
    OssAccessUrl selectLatest(@Param("fileId") Long fileId, @Param("accessType") String accessType);
}