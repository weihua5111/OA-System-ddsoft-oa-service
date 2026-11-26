package org.flowengine.answer.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.answer.infrastructure.persistence.QaQuestionPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 问答问题 Mapper。
 * 20261126-chenweihua：广场分页（tab 动态条件 + hot 权重排序）、相似推荐（双字 gram ILIKE 重叠）、
 * 到期悬赏扫描、幂等退还守卫四条非平凡 SQL 落 XML（mapper/answer/QaQuestionMapper.xml，
 * 参数化零拼接）；其余 CRUD 走 BaseMapper + LambdaQueryWrapper。
 *
 * <p>similarByTitle 弃 pg_trgm similarity()：实测 Windows PG 中文 similarity 恒 0，
 * 改由仓储实现侧生成相邻双字 gram（去空白标点、去重、上限 8），XML 按命中数排序。
 */
@Mapper
public interface QaQuestionMapper extends BaseMapper<QaQuestionPO> {

    /** 广场分页：tab=latest/hot/bounty/unanswered + 分类/标签/关键词/状态筛选（XML 动态条件） */
    Page<QaQuestionPO> page(Page<QaQuestionPO> page,
                            @Param("tab") String tab,
                            @Param("categoryId") Long categoryId,
                            @Param("tagId") Long tagId,
                            @Param("keyword") String keyword,
                            @Param("status") String status);

    /** 相似问题推荐：双字 gram ILIKE 重叠，按命中数降序 + create_time 降序取前 limit */
    List<QaQuestionPO> similarByTitle(@Param("grams") List<String> grams, @Param("limit") int limit);

    /** 到期未结算悬赏：bounty_status='active' AND bounty_deadline &lt; now */
    List<QaQuestionPO> selectExpiredBounties(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /** 幂等守卫：仅 active→refunded，返回影响行数（=1 才允许退积分） */
    int refundIfActive(@Param("id") Long id);
}
