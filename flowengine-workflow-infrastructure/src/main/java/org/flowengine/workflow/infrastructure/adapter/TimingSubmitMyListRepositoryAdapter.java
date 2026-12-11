package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.TimingSubmitMyListRow;
import org.flowengine.workflow.domain.repository.TimingSubmitMyListRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMyListMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitMyListPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 定时提交「我的列表」查询仓储适配器（DDD Infrastructure 层）。
 *
 * <p>AD-002 第七批（TimingSubmitApiService 注入端口化）新增：
 * 薄委托 {@link TimingSubmitMyListMapper}，把联表投影 PO 收敛为
 * {@link TimingSubmitMyListRow} 五字段领域投影（应用层只消费这五列）。
 * SQL 口径（联表、删除可见性、排序、分页）全部由 Mapper 既有 SQL 承载。
 */
@Component
@RequiredArgsConstructor
public class TimingSubmitMyListRepositoryAdapter implements TimingSubmitMyListRepository {

    private final TimingSubmitMyListMapper timingSubmitMyListMapper;

    /** {@inheritDoc} 三参原样转交（userId/limit/offset 顺序逐字一致），逐行收敛为领域投影。 */
    @Override
    public List<TimingSubmitMyListRow> listMyTimingSubmit(String userId, int limit, int offset) {
        List<TimingSubmitMyListPO> poList = timingSubmitMyListMapper.selectMyTimingSubmitList(userId, limit, offset);
        if (poList == null) {
            return null;
        }
        return poList.stream()
                .map(TimingSubmitMyListRepositoryAdapter::toRow)
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public long countMyTimingSubmit(String userId) {
        return timingSubmitMyListMapper.countMyTimingSubmitList(userId);
    }

    /**
     * 投影 PO 转领域读侧投影（逐字段，禁反射/BeanUtils；只取应用层消费的五列）。
     */
    private static TimingSubmitMyListRow toRow(TimingSubmitMyListPO po) {
        if (po == null) {
            return null;
        }
        return new TimingSubmitMyListRow(
                po.getInstId(),
                po.getTitle(),
                po.getTimingSubmitTime(),
                po.getStatus(),
                po.getCreateTime());
    }
}