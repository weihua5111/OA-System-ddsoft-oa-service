package org.flowengine.admin.application.oa.project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.RankingDTO;
import org.flowengine.admin.application.oa.project.dto.RankingQuery;
import org.flowengine.admin.application.oa.project.dto.RankingQueryDTO;
import org.flowengine.admin.application.oa.project.dto.RankingItemDTO;
import org.flowengine.common.result.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * OA排名应用服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class OaRankingAppService {

    /**
     * 获取排行榜列表 (新版)
     *
     * @param query 查询参数
     * @return 排行榜分页结果
     */
    public PageResult<RankingDTO> listRanking(RankingQuery query) {
        log.info("获取排行榜: type={}, category={}, pageNum={}, pageSize={}",
                query.type(), query.category(), query.pageNum(), query.pageSize());

        List<RankingDTO> rankings = generateMockRankings(query);
        long total = 50L;

        return PageResult.of(rankings, total, query.pageNum(), query.pageSize());
    }

    /**
     * 获取排行榜列表 (旧版兼容)
     *
     * @param query 查询参数
     * @return 排行榜列表
     */
    public List<RankingItemDTO> getRankingList(RankingQueryDTO query) {
        log.info("获取排行榜(旧版): type={}", query.getType());
        return new ArrayList<>();
    }

    /**
     * 生成模拟排行榜数据
     */
    private List<RankingDTO> generateMockRankings(RankingQuery query) {
        List<RankingDTO> rankings = new ArrayList<>();
        String typeDesc = query.getTypeDesc();
        int startRank = (query.pageNum() - 1) * query.pageSize();

        List<String[]> mockUsers = List.of(
                new String[]{"1001", "张三", "技术部"},
                new String[]{"1002", "李四", "市场部"},
                new String[]{"1003", "王五", "产品部"},
                new String[]{"1004", "赵六", "设计部"},
                new String[]{"1005", "孙七", "运营部"},
                new String[]{"1006", "周八", "财务部"},
                new String[]{"1007", "吴九", "人事部"},
                new String[]{"1008", "郑十", "行政部"},
                new String[]{"1009", "钱一", "采购部"},
                new String[]{"1010", "陈二", "质检部"}
        );

        int dataSize = Math.min(query.pageSize(), mockUsers.size() - (startRank % mockUsers.size()));
        for (int i = 0; i < dataSize; i++) {
            int actualIndex = (startRank + i) % mockUsers.size();
            String[] user = mockUsers.get(actualIndex);
            int rank = startRank + i + 1;
            int baseScore = 100 - rank * 2;
            int taskCount = 30 - rank * 2;

            RankingDTO dto = RankingDTO.of(
                    rank,
                    Long.parseLong(user[0]),
                    user[1],
                    user[2],
                    "/api/avatar/" + user[0] + ".jpg",
                    baseScore,
                    taskCount,
                    typeDesc + "完成任务" + taskCount + "项"
            );
            rankings.add(dto);
        }

        return rankings;
    }
}
