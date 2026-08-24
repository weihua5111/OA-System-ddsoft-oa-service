package org.flowengine.admin.application.business.service.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.service.ServiceManagementService;
import org.flowengine.admin.domain.model.business.service.entity.ServiceSpecialPO;
import org.flowengine.admin.domain.model.business.service.entity.ServiceConsultPO;
import org.flowengine.admin.domain.model.business.service.entity.WorkSpecialPO;
import org.flowengine.admin.infrastructure.business.service.mapper.ServiceSpecialMapper;
import org.flowengine.admin.infrastructure.business.service.mapper.WorkSpecialMapper;
import org.flowengine.admin.infrastructure.business.service.mapper.ServiceConsultMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务管理 Service 实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceManagementServiceImpl implements ServiceManagementService {

    private final ServiceSpecialMapper serviceSpecialMapper;
    private final WorkSpecialMapper workSpecialMapper;
    private final ServiceConsultMapper serviceConsultMapper;

    private static final String DEL_FLAG_NORMAL = "0";

    // ==================== 服务专题 ====================

    @Override
    public IPage<ServiceSpecialPO> pageServiceSpecial(int pageNo, int pageSize, String keyword) {
        Page<ServiceSpecialPO> page = new Page<>(pageNo, pageSize);
        return serviceSpecialMapper.selectServiceSpecialPage(page, keyword);
    }

    @Override
    public List<ServiceSpecialPO> listServiceSpecial() {
        return serviceSpecialMapper.selectServiceSpecialAll();
    }

    @Override
    public ServiceSpecialPO getServiceSpecialById(String id) {
        return serviceSpecialMapper.selectServiceSpecialById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveServiceSpecial(ServiceSpecialPO serviceSpecial) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        if (serviceSpecial.getId() == null || serviceSpecial.getId().isBlank()) {
            serviceSpecial.setId(java.util.UUID.randomUUID().toString().replace("-", ""));
            serviceSpecial.setDelFlag(DEL_FLAG_NORMAL);
            serviceSpecial.setCreateBy(now);
            serviceSpecial.setCreateTime(nowTime);
            serviceSpecial.setUpdateBy(now);
            serviceSpecial.setUpdateTime(nowTime);

            int rows = serviceSpecialMapper.insertServiceSpecial(serviceSpecial);
            log.info("新增服务专题成功, id={}, name={}", serviceSpecial.getId(), serviceSpecial.getComprehensiveName());
            return rows > 0;
        } else {
            serviceSpecial.setUpdateBy(now);
            serviceSpecial.setUpdateTime(nowTime);

            int rows = serviceSpecialMapper.updateServiceSpecial(serviceSpecial);
            log.info("更新服务专题成功, id={}, name={}", serviceSpecial.getId(), serviceSpecial.getComprehensiveName());
            return rows > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteServiceSpecial(String id) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        int rows = serviceSpecialMapper.deleteServiceSpecial(id, now, nowTime);
        log.info("删除服务专题, id={}, rows={}", id, rows);
        return rows > 0;
    }

    @Override
    public Long getServiceSpecialCount() {
        return serviceSpecialMapper.selectServiceSpecialCount();
    }

    // ==================== 工作专题(平台) ====================

    @Override
    public IPage<WorkSpecialPO> pageWorkSpecial(int pageNo, int pageSize, String keyword) {
        Page<WorkSpecialPO> page = new Page<>(pageNo, pageSize);
        return workSpecialMapper.selectWorkSpecialPage(page, keyword);
    }

    @Override
    public List<WorkSpecialPO> listWorkSpecial() {
        return workSpecialMapper.selectWorkSpecialAll();
    }

    @Override
    public WorkSpecialPO getWorkSpecialById(String id) {
        return workSpecialMapper.selectWorkSpecialById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveWorkSpecial(WorkSpecialPO workSpecial) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        if (workSpecial.getId() == null || workSpecial.getId().isBlank()) {
            workSpecial.setId(java.util.UUID.randomUUID().toString().replace("-", ""));
            workSpecial.setDelFlag(DEL_FLAG_NORMAL);
            workSpecial.setCreateBy(now);
            workSpecial.setCreateTime(nowTime);
            workSpecial.setUpdateBy(now);
            workSpecial.setUpdateTime(nowTime);

            int rows = workSpecialMapper.insertWorkSpecial(workSpecial);
            log.info("新增工作专题成功, id={}, name={}", workSpecial.getId(), workSpecial.getName());
            return rows > 0;
        } else {
            workSpecial.setUpdateBy(now);
            workSpecial.setUpdateTime(nowTime);

            int rows = workSpecialMapper.updateWorkSpecial(workSpecial);
            log.info("更新工作专题成功, id={}, name={}", workSpecial.getId(), workSpecial.getName());
            return rows > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteWorkSpecial(String id) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        int rows = workSpecialMapper.deleteWorkSpecial(id, now, nowTime);
        log.info("删除工作专题, id={}, rows={}", id, rows);
        return rows > 0;
    }

    @Override
    public Long getWorkSpecialCount() {
        return workSpecialMapper.selectWorkSpecialCount();
    }

    // ==================== 服务咨询 ====================

    @Override
    public IPage<ServiceConsultPO> pageServiceConsult(String serviceId, int pageNo, int pageSize) {
        Page<ServiceConsultPO> page = new Page<>(pageNo, pageSize);
        return serviceConsultMapper.selectServiceConsultPage(page, serviceId);
    }

    @Override
    public ServiceConsultPO getServiceConsultById(String id) {
        return serviceConsultMapper.selectServiceConsultById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean submitServiceConsult(ServiceConsultPO serviceConsult) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        serviceConsult.setId(java.util.UUID.randomUUID().toString().replace("-", ""));
        serviceConsult.setStatus(ServiceConsultPO.STATUS_PENDING);
        serviceConsult.setDelFlag(DEL_FLAG_NORMAL);
        serviceConsult.setCreateBy(now);
        serviceConsult.setCreateTime(nowTime);
        serviceConsult.setUpdateBy(now);
        serviceConsult.setUpdateTime(nowTime);

        int rows = serviceConsultMapper.insertServiceConsult(serviceConsult);
        log.info("提交服务咨询成功, id={}, serviceId={}", serviceConsult.getId(), serviceConsult.getServiceId());
        return rows > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean replyServiceConsult(String id, String answer) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        ServiceConsultPO consult = serviceConsultMapper.selectServiceConsultById(id);
        if (consult == null) {
            log.warn("服务咨询不存在, id={}", id);
            return false;
        }

        consult.setAnswer(answer);
        consult.setAnswerTime(nowTime);
        consult.setAnswerBy(now);
        consult.setStatus(ServiceConsultPO.STATUS_REPLIED);
        consult.setUpdateBy(now);
        consult.setUpdateTime(nowTime);

        int rows = serviceConsultMapper.updateServiceConsult(consult);
        log.info("回复服务咨询成功, id={}", id);
        return rows > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteServiceConsult(String id) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        int rows = serviceConsultMapper.deleteServiceConsult(id, now, nowTime);
        log.info("删除服务咨询, id={}, rows={}", id, rows);
        return rows > 0;
    }

    @Override
    public Long getServiceConsultCount(String serviceId) {
        return serviceConsultMapper.selectServiceConsultCount(serviceId);
    }

    // ==================== 辅助方法 ====================

    private String getNowUser() {
        try {
            if (StpUtil.isLogin()) {
                return StpUtil.getLoginIdAsString();
            }
        } catch (Exception e) {
            log.debug("获取当前用户失败", e);
        }
        return "system";
    }
}
