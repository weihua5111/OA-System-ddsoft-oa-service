package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioViewSession;

/**
 * Studio 视口会话 Mapper
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Mapper
public interface StudioViewSessionMapper extends BaseMapper<StudioViewSession> {

    /**
     * 幂等 upsert：已存在（del_flag='0'）则覆盖 x/y/zoom，否则新增。
     * <p>
     * 20260930-chenweihua：用 PostgreSQL ON CONFLICT 替代「先 update 失败再 insert」，
     * 消除并发双写导致的唯一索引冲突，且写路径由 2 次往返降为 1 次；
     * 逻辑删除行（del_flag='1'）不参与部分唯一索引，冲突不命中时照常插新行。
     */
    @Insert("INSERT INTO studio_view_session (id, user_id, project_id, page_id, view_x, view_y, view_zoom, update_time, del_flag) " +
            "VALUES (#{id}, #{userId}, #{projectId}, #{pageId}, #{viewX}, #{viewY}, #{viewZoom}, #{updateTime}, #{delFlag}) " +
            "ON CONFLICT (user_id, project_id, page_id) WHERE del_flag = '0' DO UPDATE SET " +
            "view_x = EXCLUDED.view_x, view_y = EXCLUDED.view_y, view_zoom = EXCLUDED.view_zoom, update_time = EXCLUDED.update_time")
    int upsert(StudioViewSession entity);
}