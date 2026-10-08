package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.entity.FeRsvTicketPrioRule;
import org.flowengine.reservation.domain.repository.FeRsvTicketPrioRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 工单优先级判定规则应用服务。
 * 20261007-chenweihua：D-1 补齐 /reservation/prio-rule/{page,save,remove}，对齐 §1.4。
 * 此前仅有仓储、无应用服务，后台「优先级规则」页 404。
 * 规则以「条件 → 优先级」声明，条件表达式落在 field_code/operator/value 三列，
 * 前端精简表单把整段条件塞进 condition 字段，由控制器翻译为这三列。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TicketPrioRuleApplicationService {

    private final FeRsvTicketPrioRuleRepository prioRuleRepository;

    /** 分页查规则 */
    public PageResultVO<FeRsvTicketPrioRule> page(Integer pageNum, Integer pageSize, Long serviceId, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvTicketPrioRule> result = prioRuleRepository.selectPage(new Page<>(num, size), serviceId, keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }

    /** 规则详情 */
    public FeRsvTicketPrioRule detail(Long id) {
        return prioRuleRepository.selectById(id);
    }

    /** 保存规则（新增或更新） */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvTicketPrioRule rule) {
        if (rule == null) {
            throw new ServiceException("优先级规则不能为空");
        }
        if (StringUtils.isBlank(rule.getName())) {
            throw new ServiceException("规则名称不能为空");
        }
        if (StringUtils.isBlank(rule.getTargetPrio())) {
            throw new ServiceException("目标优先级不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        if (rule.getId() == null) {
            rule.setDelFlag("0");
            rule.setEnabled(rule.getEnabled() == null ? "0" : rule.getEnabled());
            rule.setCreateTime(now);
            rule.setUpdateTime(now);
            return prioRuleRepository.insert(rule);
        }
        rule.setUpdateTime(now);
        prioRuleRepository.update(rule);
        return rule.getId();
    }

    /** 逻辑删除规则 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("规则主键不能为空");
        }
        prioRuleRepository.deleteById(id);
    }
}
