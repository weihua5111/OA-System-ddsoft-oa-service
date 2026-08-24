package org.flowengine.admin.application.business.service.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.domain.model.business.service.entity.ServiceSpecialPO;
import org.flowengine.admin.domain.model.business.service.entity.ServiceConsultPO;
import org.flowengine.admin.domain.model.business.service.entity.WorkSpecialPO;

import java.util.List;

/**
 * 服务管理 Service 接口
 *
 * @author 陈伟华
 */
public interface ServiceManagementService {

    // ==================== 服务专题 ====================

    /**
     * 分页查询服务专题
     */
    IPage<ServiceSpecialPO> pageServiceSpecial(int pageNo, int pageSize, String keyword);

    /**
     * 查询所有服务专题
     */
    List<ServiceSpecialPO> listServiceSpecial();

    /**
     * 根据ID查询服务专题
     */
    ServiceSpecialPO getServiceSpecialById(String id);

    /**
     * 保存服务专题
     */
    boolean saveServiceSpecial(ServiceSpecialPO serviceSpecial);

    /**
     * 删除服务专题
     */
    boolean deleteServiceSpecial(String id);

    /**
     * 获取服务专题总数
     */
    Long getServiceSpecialCount();

    // ==================== 工作专题(平台) ====================

    /**
     * 分页查询工作专题
     */
    IPage<WorkSpecialPO> pageWorkSpecial(int pageNo, int pageSize, String keyword);

    /**
     * 查询所有工作专题
     */
    List<WorkSpecialPO> listWorkSpecial();

    /**
     * 根据ID查询工作专题
     */
    WorkSpecialPO getWorkSpecialById(String id);

    /**
     * 保存工作专题
     */
    boolean saveWorkSpecial(WorkSpecialPO workSpecial);

    /**
     * 删除工作专题
     */
    boolean deleteWorkSpecial(String id);

    /**
     * 获取工作专题总数
     */
    Long getWorkSpecialCount();

    // ==================== 服务咨询 ====================

    /**
     * 分页查询服务咨询
     */
    IPage<ServiceConsultPO> pageServiceConsult(String serviceId, int pageNo, int pageSize);

    /**
     * 根据ID查询服务咨询
     */
    ServiceConsultPO getServiceConsultById(String id);

    /**
     * 提交服务咨询
     */
    boolean submitServiceConsult(ServiceConsultPO serviceConsult);

    /**
     * 回复服务咨询
     */
    boolean replyServiceConsult(String id, String answer);

    /**
     * 删除服务咨询
     */
    boolean deleteServiceConsult(String id);

    /**
     * 获取服务咨询总数
     */
    Long getServiceConsultCount(String serviceId);
}
