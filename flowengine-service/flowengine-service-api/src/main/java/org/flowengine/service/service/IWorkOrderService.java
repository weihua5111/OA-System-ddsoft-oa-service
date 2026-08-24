package org.flowengine.service.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import org.flowengine.service.domain.bo.WorkOrderBo;
import org.flowengine.service.domain.entity.WorkOrder;
import org.flowengine.service.domain.entity.WorkOrderLog;
import org.flowengine.service.domain.entity.WorkOrderReply;

import java.util.List;
import java.util.Map;

/**
 * 工单Service接口
 */
public interface IWorkOrderService extends IService<WorkOrder> {

    /**
     * 分页查询工单
     */
    IPage<WorkOrder> queryPageList(WorkOrderBo bo);

    /**
     * 查询我的工单
     */
    IPage<WorkOrder> queryMyPageList(WorkOrderBo bo, Long userId);

    /**
     * 查询工单详情
     */
    WorkOrder queryById(Long id);

    /**
     * 根据工单编号查询
     */
    WorkOrder queryByOrderNo(String orderNo);

    /**
     * 创建工单
     */
    Long insertByBo(WorkOrderBo bo, Long userId, String userName);

    /**
     * 更新工单
     */
    Boolean updateByBo(WorkOrderBo bo);

    /**
     * 删除工单
     */
    Boolean deleteById(Long id);

    /**
     * 回复工单
     */
    Boolean reply(Long orderId, String content, Integer replyType, Long userId, String userName, Boolean isInternal);

    /**
     * 分配工单
     */
    Boolean assign(Long orderId, Long handleUserId, String handleUserName, Long operatorId, String operatorName);

    /**
     * 更改状态
     */
    Boolean updateState(Long orderId, Integer state, Long operatorId, String operatorName);

    /**
     * 关闭工单
     */
    Boolean close(Long orderId, Long userId, String userName);

    /**
     * 获取操作日志
     */
    List<WorkOrderLog> getLogs(Long orderId);

    /**
     * 获取回复列表
     */
    List<WorkOrderReply> getReplies(Long orderId);

    /**
     * 批量删除工单
     */
    Boolean deleteByIds(List<Long> ids);

    /**
     * 获取工单状态统计
     */
    Map<Integer, Long> getStateStatistics();

    /**
     * 获取工单优先级统计
     */
    Map<Integer, Long> getPriorityStatistics();
}
