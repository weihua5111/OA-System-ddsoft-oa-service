package org.flowengine.monitor.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumMonthPO;
import java.util.List;

/**
 * 月工作纪实 Mapper
 */
public interface FeOaDocSumMonthMapper extends BaseMapper<FeOaDocSumMonthPO> {

    List<FeOaDocSumMonthPO> selectList(
            @Param("userName") String userName,
            @Param("deptName") String deptName,
            @Param("year") Integer year,
            @Param("month") Integer month,
            @Param("status") Integer status,
            @Param("currentUserId") Long currentUserId);

    long selectCount(
            @Param("userName") String userName,
            @Param("deptName") String deptName,
            @Param("year") Integer year,
            @Param("month") Integer month,
            @Param("status") Integer status,
            @Param("currentUserId") Long currentUserId);
}
