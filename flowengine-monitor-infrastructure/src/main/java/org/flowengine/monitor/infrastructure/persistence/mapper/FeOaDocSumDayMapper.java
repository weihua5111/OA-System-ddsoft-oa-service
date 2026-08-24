package org.flowengine.monitor.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumDayPO;
import java.time.LocalDate;
import java.util.List;

/**
 * 日工作纪实 Mapper
 */
public interface FeOaDocSumDayMapper extends BaseMapper<FeOaDocSumDayPO> {

    List<FeOaDocSumDayPO> selectList(
            @Param("userName") String userName,
            @Param("deptName") String deptName,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("status") Integer status,
            @Param("currentUserId") Long currentUserId);

    long selectCount(
            @Param("userName") String userName,
            @Param("deptName") String deptName,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("status") Integer status,
            @Param("currentUserId") Long currentUserId);
}
