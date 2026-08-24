package org.flowengine.monitor.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumQuarterPO;
import java.util.List;

/**
 * 季度工作纪实 Mapper
 */
public interface FeOaDocSumQuarterMapper extends BaseMapper<FeOaDocSumQuarterPO> {

    List<FeOaDocSumQuarterPO> selectList(
            @Param("userName") String userName,
            @Param("deptName") String deptName,
            @Param("year") Integer year,
            @Param("quarter") Integer quarter,
            @Param("status") Integer status,
            @Param("currentUserId") Long currentUserId);

    long selectCount(
            @Param("userName") String userName,
            @Param("deptName") String deptName,
            @Param("year") Integer year,
            @Param("quarter") Integer quarter,
            @Param("status") Integer status,
            @Param("currentUserId") Long currentUserId);
}
