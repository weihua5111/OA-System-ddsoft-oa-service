package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.projection.HrPostView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.infrastructure.hr.mapper.HrEmployeeProjectionMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 员工/部门/岗位只读投影仓储实现。
 * 20261117-chenweihua：分页用 MyBatis-Plus Page（PaginationInnerInterceptor 物理分页），
 * 出参收敛为领域 PageResult，不把 IPage 泄漏到端口签名（照 T3 仓储同构口径）。
 */
@RequiredArgsConstructor
@Repository
public class HrEmployeeProjectionRepositoryImpl implements HrEmployeeProjectionRepository {

    private final HrEmployeeProjectionMapper mapper;

    @Override
    public PageResult<HrEmployeeView> selectEmployeePage(int pageNum, int pageSize, String keyword, Long deptId, String status) {
        Page<HrEmployeeView> page = mapper.selectEmployeePage(new Page<>(pageNum, pageSize), keyword, deptId, status);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public HrEmployeeView selectEmployeeByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        return mapper.selectEmployeeByUserId(userId);
    }

    @Override
    public List<Long> selectPostIdsByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return mapper.selectPostIdsByUserId(userId);
    }

    @Override
    public String selectMaxEmployeeNoByPrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return null;
        }
        return mapper.selectMaxEmployeeNoByPrefix(prefix);
    }

    @Override
    public boolean existsEmployeeNo(String employeeNo) {
        if (employeeNo == null || employeeNo.isBlank()) {
            return false;
        }
        return mapper.countByEmployeeNo(employeeNo) > 0;
    }

    @Override
    public List<HrDeptView> selectDeptList(String keyword, String status) {
        return mapper.selectDeptList(keyword, status);
    }

    @Override
    public List<HrPostView> selectPostList(String keyword, String status) {
        return mapper.selectPostList(keyword, status);
    }
}