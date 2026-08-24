package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.UserStampUsagePO;

import java.util.List;
import java.util.Map;

/**
 * 用户签章使用记录Mapper
 */
@Mapper
public interface UserStampUsageMapper extends BaseMapper<UserStampUsagePO> {

    /**
     * 根据用户ID查询签章使用列表
     */
    List<Map<String, Object>> selectUsageListByUserId(
            @Param("userId") String userId,
            @Param("businessType") String businessType,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 根据业务查询使用记录
     */
    List<Map<String, Object>> selectByBusiness(
            @Param("businessType") String businessType,
            @Param("businessId") String businessId);

    /**
     * 根据实例查询使用记录
     */
    List<Map<String, Object>> selectByInstance(
            @Param("businessId") String businessId,
            @Param("stepId") String stepId);

    /**
     * 根据实例和步骤查询使用记录
     */
    List<Map<String, Object>> selectByInstanceAndStep(
            @Param("businessId") String businessId,
            @Param("stepId") String stepId);
}
