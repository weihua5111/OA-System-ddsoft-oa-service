package org.flowengine.common.mybatis.handler;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.core.handlers.PostInitTableInfoHandler;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import org.apache.ibatis.session.Configuration;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.core.utils.reflect.ReflectUtils;

/**
 * 修改表信息初始化方式
 * <p>
 * 目前用于全局修改是否使用逻辑删除。
 * <p>
 * 适配 MyBatis-Plus 3.5.17：{@code postTableInfo} 返回类型由 {@code void} 改为 {@code TableInfo}，
 * 必须返回原 TableInfo 实例（链路式处理）。
 *
 * @author 陈伟华
 */
public class PlusPostInitTableInfoHandler implements PostInitTableInfoHandler {

    @Override
    public TableInfo postTableInfo(TableInfo tableInfo, Configuration configuration) {
        String flag = SpringUtils.getProperty("mybatis-plus.enableLogicDelete", "true");
        // 只有关闭时 统一设置false 为true时mp自动判断不处理
        if (!Convert.toBool(flag)) {
            ReflectUtils.setFieldValue(tableInfo, "withLogicDelete", false);
        }
        // 必须返回处理后的 TableInfo（3.5.13+ 链路式 API）
        return tableInfo;
    }

}
