package org.flowengine.wiki.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.wiki.infrastructure.persistence.WikiArticlePO;
import org.flowengine.wiki.infrastructure.persistence.WikiCountRow;

import java.util.List;

/**
 * 20261127-chenweihua
 * 文档 Mapper：单表 CRUD 走 BaseMapper；只有「按空间/目录聚合已发布文档数」两条
 * GROUP BY 查询落注解 SQL（返回类型化行，一次查回整页目录的计数，避免 N+1）。
 * 调用方保证入参集合非空——空集合拼出 IN () 是语法错误。
 */
@Mapper
public interface WikiArticleMapper extends BaseMapper<WikiArticlePO> {

    @Select("""
            <script>
            SELECT space_id AS target_id, count(*) AS cnt
            FROM fe_wiki_article
            WHERE del_flag = '0' AND status = 'published'
              AND space_id IN
              <foreach collection="spaceIds" item="sid" open="(" separator="," close=")">#{sid}</foreach>
            GROUP BY space_id
            </script>
            """)
    List<WikiCountRow> countPublishedBySpaceIds(@Param("spaceIds") List<Long> spaceIds);

    @Select("""
            <script>
            SELECT category_id AS target_id, count(*) AS cnt
            FROM fe_wiki_article
            WHERE del_flag = '0' AND status = 'published'
              AND category_id IN
              <foreach collection="categoryIds" item="cid" open="(" separator="," close=")">#{cid}</foreach>
            GROUP BY category_id
            </script>
            """)
    List<WikiCountRow> countPublishedByCategoryIds(@Param("categoryIds") List<Long> categoryIds);
}
