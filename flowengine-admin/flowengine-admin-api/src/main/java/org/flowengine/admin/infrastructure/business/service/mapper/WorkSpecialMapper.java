package org.flowengine.admin.infrastructure.business.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.service.entity.WorkSpecialPO;

import java.util.List;

/**
 * 工作专题(平台) Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface WorkSpecialMapper extends BaseMapper<WorkSpecialPO> {

    /**
     * 分页查询工作专题
     */
    IPage<WorkSpecialPO> selectWorkSpecialPage(Page<WorkSpecialPO> page, @Param("keyword") String keyword);

    /**
     * 根据ID查询工作专题
     */
    WorkSpecialPO selectWorkSpecialById(@Param("id") String id);

    /**
     * 新增工作专题
     */
    int insertWorkSpecial(WorkSpecialPO workSpecial);

    /**
     * 更新工作专题
     */
    int updateWorkSpecial(WorkSpecialPO workSpecial);

    /**
     * 删除工作专题(逻辑删除)
     */
    int deleteWorkSpecial(@Param("id") String id, @Param("updateBy") String updateBy, @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 查询工作专题总数
     */
    Long selectWorkSpecialCount();

    /**
     * 查询所有工作专题(不分页)
     */
    List<WorkSpecialPO> selectWorkSpecialAll();

    /**
     * 根据栏目ID查询工作专题
     */
    List<WorkSpecialPO> selectWorkSpecialByColumnId(@Param("columnId") String columnId);
}
