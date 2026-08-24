package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO;

import java.util.List;

/**
 * OA项目管理Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaProjectMapper extends BaseMapper<FeOaProjectPO> {

    /**
     * 分页查询项目列表
     */
    IPage<FeOaProjectPO> selectProjectPage(Page<?> page,
                                           @Param("keyword") String keyword,
                                           @Param("status") String status,
                                           @Param("leaderId") String leaderId);

    /**
     * 根据ID查询项目详情
     */
    FeOaProjectPO selectProjectDetailById(@Param("id") String id);

    /**
     * 查询项目列表(不含分页)
     */
    List<FeOaProjectPO> selectProjectList(@Param("status") String status,
                                          @Param("leaderId") String leaderId);

    /**
     * 更新项目状态
     */
    int updateProjectStatus(@Param("id") String id, @Param("status") String status, @Param("updateBy") String updateBy);

    /**
     * 更新项目进度
     */
    int updateProjectProgress(@Param("id") String id, @Param("progress") Integer progress, @Param("updateBy") String updateBy);

    /**
     * 冻结/解冻项目
     */
    int updateProjectLockFlag(@Param("id") String id, @Param("lockFlag") String lockFlag, @Param("updateBy") String updateBy);

    /**
     * 统计项目总数
     */
    long countTotal();

    /**
     * 统计各状态项目数量
     */
    long countByStatus(@Param("status") String status);

    /**
     * 统计本月新增项目数量
     */
    long countMonthNew();

    /**
     * 统计本月完成项目数量
     */
    long countMonthCompleted();

    /**
     * 统计即将到期项目数量(7天内)
     */
    long countSoonExpire();

    /**
     * 统计已超时项目数量
     */
    long countOverdue();
}
