package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import org.flowengine.hr.domain.core.repository.HrEmployeeExtensionRepository;
import org.flowengine.infrastructure.hr.mapper.HrEmployeeExtensionWriteMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工扩展信息只写仓储实现（sys_user_extension 四列）。
 * 20261117-chenweihua：id 用 IdWorker 雪花（与实体 ASSIGN_ID 同一发号器）；
 * 审计列存登录用户 id 字符串（HrAudit 口径在应用层取值后传入）；租户列由拦截器追加。
 */
@RequiredArgsConstructor
@Repository
public class HrEmployeeExtensionRepositoryImpl implements HrEmployeeExtensionRepository {

    private final HrEmployeeExtensionWriteMapper mapper;

    @Override
    public int insertHireInfo(Long userId, Long jobLevelId, LocalDate hireDate, String bankCard,
                              Long primaryPostId, String operator) {
        return mapper.insertHireInfo(IdWorker.getId(), userId, jobLevelId, hireDate, bankCard,
                primaryPostId, operator, LocalDateTime.now());
    }

    @Override
    public int updateJobLevel(Long userId, Long jobLevelId, String operator) {
        return mapper.updateJobLevel(userId, jobLevelId, operator, LocalDateTime.now());
    }

    @Override
    public int updatePrimaryPost(Long userId, Long primaryPostId, String operator) {
        return mapper.updatePrimaryPost(userId, primaryPostId, operator, LocalDateTime.now());
    }
}