package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaServiceUsagePO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 服务使用记录 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaServiceUsageMapper extends BaseMapper<OaServiceUsagePO> {

    /**
     * 分页查询使用记录
     */
    IPage<OaServiceUsagePO> selectUsagePage(Page<?> page,
                                             @Param("serviceId") String serviceId,
                                             @Param("userId") String userId,
                                             @Param("usageType") String usageType,
                                             @Param("status") String status);

    /**
     * 查询用户对服务的使用记录
     */
    List<OaServiceUsagePO> selectByUserAndService(@Param("userId") String userId,
                                                   @Param("serviceId") String serviceId);

    /**
     * 统计用户使用服务情况
     */
    List<Map<String, Object>> selectUserUsageStat(@Param("userId") String userId);

    /**
     * 统计服务被使用情况
     */
    List<Map<String, Object>> selectServiceUsageStat(@Param("serviceId") String serviceId);

    /**
     * 批量插入使用记录
     */
    int batchInsert(@Param("list") List<OaServiceUsagePO> list);

    /**
     * 更新使用记录状态
     */
    int updateStatus(@Param("id") String id, @Param("status") String status, @Param("endTime") LocalDateTime endTime);

    /**
     * 结束活跃的使用记录
     */
    int endActiveUsage(@Param("userId") String userId, @Param("serviceId") String serviceId);
}
