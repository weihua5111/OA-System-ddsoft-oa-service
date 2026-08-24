package org.flowengine.appbusiness.persistence.oaproject.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oaproject.project.po.ProjectLogPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 项目日志Mapper
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Repository
public interface ProjectLogMapper extends BaseMapper<ProjectLogPO> {

    /**
     * 查询项目日志列表
     */
    List<ProjectLogPO> selectLogListByProjectId(@Param("projectId") Long projectId);

    /**
     * 插入日志
     */
    int insertLog(@Param("log") ProjectLogPO log);
}
