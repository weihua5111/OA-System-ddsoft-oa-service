package org.flowengine.admin.infrastructure.personnel.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeEducationPO;

import java.util.List;

/**
 * 员工学历信息 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface EmployeeEducationMapper extends BaseMapper<EmployeeEducationPO> {

    /**
     * 根据员工ID查询
     */
    List<EmployeeEducationPO> selectByEmployeeId(@Param("employeeId") String employeeId);

    /**
     * 根据ID查询
     */
    EmployeeEducationPO selectById(@Param("id") String id);

    /**
     * 删除员工学历
     */
    int deleteByEmployeeId(@Param("employeeId") String employeeId);

    /**
     * 插入
     */
    int insert(EmployeeEducationPO education);

    /**
     * 更新
     */
    int updateById(EmployeeEducationPO education);

    /**
     * 删除
     */
    int deleteById(@Param("id") String id);
}
