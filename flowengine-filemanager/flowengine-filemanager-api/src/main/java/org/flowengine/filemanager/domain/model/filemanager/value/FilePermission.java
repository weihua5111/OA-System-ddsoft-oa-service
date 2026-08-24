package org.flowengine.filemanager.domain.model.filemanager.value;

import lombok.Getter;

/**
 * 20260402-文件权限值对象
 *
 * 定义文件操作的各种权限类型
 * 值对象是不可变的，只能通过工厂方法创建
 *
 * @author 陈伟华
 */
@Getter
public enum FilePermission {

    // ==================== 基础权限 ====================

    /** 读取权限 */
    READ("read", "读取", 1),

    /** 下载权限 */
    DOWNLOAD("download", "下载", 2),

    /** 编辑权限 */
    EDIT("edit", "编辑", 3),

    /** 删除权限 */
    DELETE("delete", "删除", 4),

    /** 创建权限 */
    CREATE("create", "创建", 5),

    /** 所有者权限 */
    OWNER("owner", "所有者", 99),

    /** 日志读取权限 */
    LOGGER("logger", "日志读取", 6);

    /** 权限编码 */
    private final String code;

    /** 权限名称 */
    private final String name;

    /** 权限级别 */
    private final int level;

    FilePermission(String code, String name, int level) {
        this.code = code;
        this.name = name;
        this.level = level;
    }

    /**
     * 20260402-根据权限编码获取枚举
     *
     * @param code 权限编码
     * @return 对应的枚举值，如果未找到则返回null
     */
    public static FilePermission fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (FilePermission permission : values()) {
            if (permission.code.equals(code)) {
                return permission;
            }
        }
        return null;
    }

    /**
     * 20260402-检查是否具有某项权限
     *
     * @param flag 权限标志（0-无, 1-有）
     * @return true 表示有权限
     */
    public static boolean hasPermission(String flag) {
        return "1".equals(flag);
    }

    /**
     * 20260402-检查是否为所有者
     *
     * @param ownerFlag 所有者标志
     * @return true 表示是所有者
     */
    public static boolean isOwner(String ownerFlag) {
        return hasPermission(ownerFlag);
    }

    /**
     * 20260402-检查是否可读取
     *
     * @param readFlag 读取标志
     * @return true 表示可读取
     */
    public static boolean canRead(String readFlag) {
        return hasPermission(readFlag);
    }

    /**
     * 20260402-检查是否可下载
     *
     * @param downFlag 下载标志
     * @return true 表示可下载
     */
    public static boolean canDownload(String downFlag) {
        return hasPermission(downFlag);
    }

    /**
     * 20260402-检查是否可编辑
     *
     * @param editFlag 编辑标志
     * @return true 表示可编辑
     */
    public static boolean canEdit(String editFlag) {
        return hasPermission(editFlag);
    }

    /**
     * 20260402-检查是否可删除
     *
     * @param delFlag 删除标志
     * @return true 表示可删除
     */
    public static boolean canDelete(String delFlag) {
        return hasPermission(delFlag);
    }

    /**
     * 20260402-检查是否可创建
     *
     * @param createFlag 创建标志
     * @return true 表示可创建
     */
    public static boolean canCreate(String createFlag) {
        return hasPermission(createFlag);
    }

    /**
     * 20260402-检查是否可读取日志
     *
     * @param loggerFlag 日志标志
     * @return true 表示可读取日志
     */
    public static boolean canReadLogger(String loggerFlag) {
        return hasPermission(loggerFlag);
    }

    /**
     * 20260402-检查权限级别是否足够
     *
     * @param flag 权限标志
     * @param requiredLevel 所需级别
     * @return true 表示权限足够
     */
    public static boolean hasLevel(String flag, int requiredLevel) {
        if (!hasPermission(flag)) {
            return false;
        }
        for (FilePermission p : values()) {
            if (p.level >= requiredLevel && p != OWNER) {
                return true;
            }
        }
        return false;
    }

    /**
     * 20260402-获取权限掩码
     *
     * @param readFlag 读取标志
     * @param downFlag 下载标志
     * @param editFlag 编辑标志
     * @param delFlag 删除标志
     * @param createFlag 创建标志
     * @param ownerFlag 所有者标志
     * @return 权限掩码
     */
    public static int getPermissionMask(String readFlag, String downFlag, String editFlag,
                                        String delFlag, String createFlag, String ownerFlag) {
        int mask = 0;
        if (hasPermission(readFlag)) mask |= 1 << READ.level;
        if (hasPermission(downFlag)) mask |= 1 << DOWNLOAD.level;
        if (hasPermission(editFlag)) mask |= 1 << EDIT.level;
        if (hasPermission(delFlag)) mask |= 1 << DELETE.level;
        if (hasPermission(createFlag)) mask |= 1 << CREATE.level;
        if (hasPermission(ownerFlag)) mask |= 1 << OWNER.level;
        return mask;
    }

    /**
     * 20260402-检查是否具有所有权限
     *
     * @param readFlag 读取标志
     * @param downFlag 下载标志
     * @param editFlag 编辑标志
     * @param delFlag 删除标志
     * @param createFlag 创建标志
     * @return true 表示具有所有权限
     */
    public static boolean hasAllPermissions(String readFlag, String downFlag, String editFlag,
                                            String delFlag, String createFlag) {
        return hasPermission(readFlag)
                && hasPermission(downFlag)
                && hasPermission(editFlag)
                && hasPermission(delFlag)
                && hasPermission(createFlag);
    }

    /**
     * 20260402-获取默认权限标志
     *
     * @param isOwner 是否为所有者
     * @return 权限标志数组
     */
    public static String[] getDefaultFlags(boolean isOwner) {
        if (isOwner) {
            return new String[]{"1", "1", "1", "1", "1", "1", "1"};
        }
        return new String[]{"0", "0", "0", "0", "0", "0", "0"};
    }
}
