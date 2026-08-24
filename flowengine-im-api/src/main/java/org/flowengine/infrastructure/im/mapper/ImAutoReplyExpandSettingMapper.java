package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.infrastructure.im.po.ImAutoReplyExpandSettingPO;

/**
 * ImAutoReplyExpandSettingMapper - Auto Reply Expand Setting Mapper
 *
 * @author ChenWeihua
 */
@Mapper
public interface ImAutoReplyExpandSettingMapper extends BaseMapper<ImAutoReplyExpandSettingPO> {

    /**
     * Increment match count for a setting.
     *
     * @param settingId the setting id
     * @return affected rows
     */
    @Update("UPDATE fe_im_auto_reply_expand_setting SET match_count = match_count + 1 WHERE setting_id = #{settingId}")
    int incrementMatchCount(@Param("settingId") String settingId);

    /**
     * Enable a setting.
     *
     * @param settingId the setting id
     * @return affected rows
     */
    @Update("UPDATE fe_im_auto_reply_expand_setting SET is_enabled = true WHERE setting_id = #{settingId}")
    int enable(@Param("settingId") String settingId);

    /**
     * Disable a setting.
     *
     * @param settingId the setting id
     * @return affected rows
     */
    @Update("UPDATE fe_im_auto_reply_expand_setting SET is_enabled = false WHERE setting_id = #{settingId}")
    int disable(@Param("settingId") String settingId);

    /**
     * Update priority for a setting.
     *
     * @param settingId the setting id
     * @param priority the new priority
     * @return affected rows
     */
    @Update("UPDATE fe_im_auto_reply_expand_setting SET priority = #{priority} WHERE setting_id = #{settingId}")
    int updatePriority(@Param("settingId") String settingId, @Param("priority") Integer priority);
}
