package org.flowengine.cms.infrastructure.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.cms.infrastructure.cms.persistence.FeCmsSitePO;

import java.util.List;
import java.util.Map;

/**
 * CMS站点Mapper
 */
public interface FeCmsSiteMapper extends BaseMapper<FeCmsSitePO> {

    /**
     * 查询所有站点
     */
    List<FeCmsSitePO> selectAll();

    /**
     * 分页查询站点列表
     */
    @Select("<script>" +
            "SELECT * FROM fe_cms_site WHERE del_flag = '0' " +
            "<if test='siteName != null and siteName != \"\"'> AND (site_name LIKE CONCAT('%', #{siteName}, '%') OR name LIKE CONCAT('%', #{siteName}, '%')) </if>" +
            "<if test='status != null and status != \"\"'> AND status = #{status} </if>" +
            " ORDER BY id ASC LIMIT #{pageSize} OFFSET #{offset}" +
            "</script>")
    List<Map<String, Object>> selectSiteList(@Param("siteName") String siteName,
                                             @Param("status") String status,
                                             @Param("offset") int offset,
                                             @Param("pageSize") int pageSize);

    /**
     * 统计站点数量
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM fe_cms_site WHERE del_flag = '0' " +
            "<if test='siteName != null and siteName != \"\"'> AND (site_name LIKE CONCAT('%', #{siteName}, '%') OR name LIKE CONCAT('%', #{siteName}, '%')) </if>" +
            "<if test='status != null and status != \"\"'> AND status = #{status} </if>" +
            "</script>")
    int selectSiteListCount(@Param("siteName") String siteName, @Param("status") String status);
}