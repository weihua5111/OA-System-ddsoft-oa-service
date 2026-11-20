package org.flowengine.indicator.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.model.IndAssessRow;
import org.flowengine.indicator.domain.model.IndHomeSummary;
import org.flowengine.indicator.domain.model.IndMetaLog;
import org.flowengine.indicator.domain.model.IndMetaUser;
import org.flowengine.indicator.domain.model.IndNoticeItem;
import org.flowengine.indicator.domain.model.IndNotifyChannel;
import org.flowengine.indicator.domain.model.IndOpsIngestRow;
import org.flowengine.indicator.domain.model.IndOpsTraceRow;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.model.IndRealtimeItem;
import org.flowengine.indicator.domain.model.IndScene;
import org.flowengine.indicator.domain.model.IndSubscription;
import org.flowengine.indicator.domain.model.IndSupervision;
import org.flowengine.indicator.domain.model.IndTicket;
import org.flowengine.indicator.domain.model.IndTodoConfig;
import org.flowengine.indicator.domain.model.IndTodoItem;
import org.flowengine.indicator.domain.repository.IndOpsRepository;
import org.flowengine.indicator.domain.repository.IndTicketRepository;
import org.flowengine.indicator.domain.support.IndNotifyChannels;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 20261115-chenweihua
 * 运营台账读应用服务（B3：考核/对标/场景/订阅/实时/采集/溯源/责任人/日志/公告/待办/首页）。
 * 只注入 Repository 端口（规范 §5.4）。
 *
 * <p>现算口径：
 * <ul>
 *   <li>考核 total = eff*0.6 + qual*0.4，rank 按 total 倒序（1 起）；</li>
 *   <li>场景 followed 按当前登录用户关注的场景 id 集合判定；</li>
 *   <li>待办 count：配置表 ticket_type 非空时按未完成工单数现算，否则取 base_count。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OpsQueryService {

    private final IndOpsRepository opsRepository;
    private final IndTicketRepository ticketRepository;
    private final IndCacheSupport cacheSupport;

    /** 考核评分（契约 assessScores：AssessRow[]）。total 与 rank 读时现算 */
    public List<IndAssessRow> assessScores() {
        List<IndAssessRow> rows = new ArrayList<>(opsRepository.findAssessScores());
        for (IndAssessRow row : rows) {
            double eff = row.getEff() == null ? 0 : row.getEff();
            double qual = row.getQual() == null ? 0 : row.getQual();
            row.setTotal(round1(eff * 0.6 + qual * 0.4));
        }
        rows.sort(Comparator.comparing(IndAssessRow::getTotal).reversed());
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).setRank(i + 1);
        }
        return rows;
    }

    /** 监测场景（契约 scenes：Scene[]）。followed 按当前用户判定 */
    public List<IndScene> scenes(Long userId) {
        List<IndScene> scenes = opsRepository.findScenes();
        if (userId == null) {
            scenes.forEach(s -> s.setFollowed(false));
            return scenes;
        }
        Set<String> followed = new HashSet<>(opsRepository.findFollowedSceneIds(userId));
        scenes.forEach(s -> s.setFollowed(followed.contains(s.getId())));
        return scenes;
    }

    /** 当前用户的订阅（契约 subscriptions） */
    public List<IndSubscription> subscriptions(Long userId) {
        return opsRepository.findSubscriptions(userId);
    }

    /** 可用通知渠道（契约 notifyChannels）。事实源 IndNotifyChannels，与写校验共用同一份目录 */
    public List<IndNotifyChannel> notifyChannels() {
        return IndNotifyChannels.all();
    }

    /** 实时值（契约 realtime：RealtimeItem[]）。SSE 不可用时前端轮询此接口兜底 */
    public List<IndRealtimeItem> realtime() {
        return opsRepository.findRealtimeItems();
    }

    /** 采集接入情况（契约 opsIngest） */
    public List<IndOpsIngestRow> opsIngest() {
        return opsRepository.findOpsIngests();
    }

    /** 血缘溯源轨迹（契约 opsTrace） */
    public List<IndOpsTraceRow> opsTrace() {
        return opsRepository.findOpsTraces();
    }

    /** 责任人清单（契约 users） */
    public List<IndMetaUser> metaUsers() {
        return opsRepository.findMetaUsers();
    }

    /** 操作日志（契约 logs） */
    public List<IndMetaLog> metaLogs() {
        return opsRepository.findMetaLogs();
    }

    /** 通知公告（契约 notices），按日期倒序 */
    public List<IndNoticeItem> notices() {
        return opsRepository.findNotices();
    }

    /** 工单（契约 tickets：Paged<Ticket>）。过滤在仓储，排序＋分页在这里（演示层口径） */
    public IndPage<IndTicket> tickets(IndQuery query) {
        List<IndTicket> list = ticketRepository.findTickets(query).getList();
        list = IndPageSupport.sortByField(list, query.getSort(), "desc".equals(query.getOrder()));
        return IndPageSupport.page(list, query);
    }

    /** 督办任务（契约 supervision：Paged<Supervision>）。演示层不分页，返回全量 */
    public IndPage<IndSupervision> supervisions() {
        List<IndSupervision> list = ticketRepository.findSupervisions();
        return IndPage.of(list, list.size());
    }

    /**
     * 待办聚合（契约 todos：TodoItem[]）。
     * 配置 ticket_type 非空 ⇒ count 取该类型未完成工单数；否则取 base_count。
     */
    public List<IndTodoItem> todos() {
        List<IndTicket> tickets = ticketRepository.findAllTickets();
        List<IndTodoItem> result = new ArrayList<>();
        for (IndTodoConfig config : opsRepository.findTodoConfigs()) {
            int count = config.getTicketType() == null
                ? (config.getBaseCount() == null ? 0 : config.getBaseCount())
                : (int) tickets.stream()
                    .filter(t -> config.getTicketType().equals(t.getType()))
                    .filter(t -> !"处理完成".equals(t.getStatus()))
                    .count();
            IndTodoItem item = new IndTodoItem();
            item.setType(config.getType());
            item.setCount(count);
            item.setRoute(config.getRoute());
            result.add(item);
        }
        return result;
    }

    /** 首页汇总（契约 homeSummary）。rate = ingested/total*100（2 位）；demoCount 接口态恒为 0。cache-aside */
    public IndHomeSummary homeSummary() {
        IndHomeSummary cached = cacheSupport.get(IndCacheSupport.HOME_KEY, IndHomeSummary.class);
        if (cached != null) {
            return cached;
        }
        IndHomeSummary summary = opsRepository.findHomeStat();
        // 20261115-chenweihua 快照行缺失（如当前租户尚无快照）兜底零值汇总——原先直接 NPE 把读接口打成 500（审计 L3）。
        // ind_home_stat 主键全局唯一，多租户下第二租户读不到首租户行；现网实质单租户，复合主键属后续项，读侧先保证不崩。
        if (summary == null) {
            summary = new IndHomeSummary();
            summary.setTotal(0);
            summary.setIngested(0);
            summary.setDirect(0);
            summary.setManual(0);
            summary.setMonitored(0);
        }
        double rate = summary.getTotal() == null || summary.getTotal() == 0
            ? 0
            : Math.round(summary.getIngested() * 10000.0 / summary.getTotal()) / 100.0;
        summary.setRate(rate);
        summary.setDemoCount(0);
        cacheSupport.put(IndCacheSupport.HOME_KEY, summary);
        return summary;
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
