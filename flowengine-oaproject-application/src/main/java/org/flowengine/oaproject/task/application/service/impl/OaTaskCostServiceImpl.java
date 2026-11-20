package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.CostAmountVO;
import org.flowengine.oaproject.task.application.dto.OaTaskCostCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCostSummaryVO;
import org.flowengine.oaproject.task.application.dto.OaTaskCostVO;
import org.flowengine.oaproject.task.application.service.OaTaskCostService;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskCostPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskCostMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 成本台账服务实现（B-P4-02）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskCostServiceImpl implements OaTaskCostService {

    private final CollabTaskCostMapper costMapper;
    private final OaTaskLogService taskLogService;

    public OaTaskCostServiceImpl(CollabTaskCostMapper costMapper,
                                 OaTaskLogService taskLogService) {
        this.costMapper = costMapper;
        this.taskLogService = taskLogService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long add(OaTaskCostCreateDTO dto, Long userId) {
        if (dto.createTaskId() == null) {
            throw new MybatisPlusException("任务不能为空");
        }
        CollabTaskCostPO po = new CollabTaskCostPO();
        po.setTaskId(dto.createTaskId());
        po.setCostType(dto.costType() == null ? "other" : dto.costType());
        po.setAmount(dto.amount() == null ? BigDecimal.ZERO : dto.amount());
        po.setEstAmount(dto.estAmount() == null ? BigDecimal.ZERO : dto.estAmount());
        po.setCurrency(dto.currency() == null ? "CNY" : dto.currency());
        po.setDescription(dto.description());
        po.setCostDate(dto.costDate());
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        costMapper.insert(po);
        // 20261120-chenweihua 补操作日志：新增成本
        taskLogService.record(dto.createTaskId(), "cost", "新增成本", null,
                po.getAmount().toPlainString() + " " + po.getCurrency(), userId, LoginHelper.getUsername());
        return po.getId();
    }

    @Override
    public List<OaTaskCostVO> list(Long taskId) {
        return costMapper.selectList(Wrappers.<CollabTaskCostPO>lambdaQuery()
                        .eq(taskId != null, CollabTaskCostPO::getTaskId, taskId)
                        .orderByDesc(CollabTaskCostPO::getCostDate))
                .stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public OaTaskCostSummaryVO summary(Long taskId) {
        List<CollabTaskCostPO> pos = costMapper.selectList(Wrappers.<CollabTaskCostPO>lambdaQuery()
                .eq(CollabTaskCostPO::getTaskId, taskId));
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalEst = BigDecimal.ZERO;
        Map<String, CostAmountVO> byType = new LinkedHashMap<>();
        for (CollabTaskCostPO po : pos) {
            BigDecimal amt = po.getAmount() == null ? BigDecimal.ZERO : po.getAmount();
            BigDecimal est = po.getEstAmount() == null ? BigDecimal.ZERO : po.getEstAmount();
            totalAmount = totalAmount.add(amt);
            totalEst = totalEst.add(est);
            CostAmountVO group = byType.getOrDefault(po.getCostType(),
                    new CostAmountVO(BigDecimal.ZERO, BigDecimal.ZERO));
            byType.put(po.getCostType(),
                    new CostAmountVO(group.amount().add(amt), group.est().add(est)));
        }
        boolean overrun = totalAmount.compareTo(totalEst) > 0;
        BigDecimal overrunBy = overrun ? totalAmount.subtract(totalEst) : BigDecimal.ZERO;
        return new OaTaskCostSummaryVO(taskId, totalAmount, totalEst, overrun, overrunBy, byType);
    }

    @Override
    public void delete(Long id) {
        // 20261120-chenweihua 先取成本快照，删除成功后补操作日志（操作人取登录态）
        CollabTaskCostPO po = costMapper.selectById(id);
        costMapper.deleteById(id);
        if (po != null) {
            taskLogService.record(po.getTaskId(), "cost", "删除成本",
                    po.getAmount() == null ? null : po.getAmount().toPlainString(), null,
                    LoginHelper.getUserId(), LoginHelper.getUsername());
        }
    }

    private OaTaskCostVO toVO(CollabTaskCostPO po) {
        return new OaTaskCostVO(po.getId(), po.getTaskId(), po.getCostType(), po.getAmount(),
                po.getEstAmount(), po.getCurrency(), po.getDescription(), po.getCostDate(),
                po.getCreateBy(), po.getCreateTime());
    }
}