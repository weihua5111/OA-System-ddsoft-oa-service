package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.entity.ImHelperReply;

import java.util.List;

/**
 * IM 聊天回复 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface ImHelperReplyMapper extends BaseMapper<ImHelperReply> {

    @Select("""
        SELECT id, pattern, pattern_type, selected_id, selected_name,
               priority_level, statistics_switch, word_content,
               menus, datas, applactions, flows, articles, files,
               is_default, tenant_id, create_by, create_time,
               update_by, update_time, del_flag
        FROM sys_im_helper_reply
        WHERE del_flag = 0 AND is_default = '1'
        ORDER BY update_time DESC
        LIMIT 1
        """)
    ImHelperReply selectDefaultReply();
}