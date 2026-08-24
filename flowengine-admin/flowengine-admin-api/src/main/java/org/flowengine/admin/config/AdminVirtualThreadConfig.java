package org.flowengine.admin.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 管理系统模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能限制（JDK 25虚拟线程）：
 * - 使用虚拟线程处理后台管理高并发操作
 * - 适用于人员管理、工资管理、考勤管理等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.admin.virtualthread.enabled（默认true）
 *
 * @author ChenWeihua
 * @note 20260402-郑文浩新增，JDK 25虚拟线程配置
 */
@AutoConfiguration
public class AdminVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(AdminVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 人员管理虚拟线程池
     * - 适用：用户CRUD、用户状态变更、部门调用、大量人员导入
     * - 虚拟线程按需创建，优先高并发人员管理操作
     */
    @Bean("adminPersonnelVirtualThreadPool")
    public ExecutorService adminPersonnelVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Admin] 人员管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 工资管理虚拟线程池
     * - 适用：工资编制、工资条生成、大量工资发放
     * - 虚拟线程按需创建
     */
    @Bean("adminSalaryVirtualThreadPool")
    public ExecutorService adminSalaryVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("admin-salary");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Admin] 工资管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 考勤管理虚拟线程池
     * - 适用：考勤记录同步、考勤统计、异常考勤处理
     * - 虚拟线程按需创建
     */
    @Bean("adminAttendanceVirtualThreadPool")
    public ExecutorService adminAttendanceVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("admin-attendance");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Admin] 考勤管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 数据导入导出虚拟线程池
     * - 适用：Excel导入、Excel导出、数据批量处理
     * - 虚拟线程按需创建，优先大量文件导入导出
     */
    @Bean("adminDataImportExportVirtualThreadPool")
    public ExecutorService adminDataImportExportVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("admin-import-export");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Admin] 数据导入导出虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 权限管理虚拟线程池
     * - 适用：颜色授权、菜单权限变更、用户颜色分配
     * - 虚拟线程按需创建
     */
    @Bean("adminPermissionVirtualThreadPool")
    public ExecutorService adminPermissionVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("admin-permission");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Admin] 权限管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 机构管理虚拟线程池
     * - 适用：组织架构查询、机构调整、岗位管理
     * - 虚拟线程按需创建
     */
    @Bean("adminOrgVirtualThreadPool")
    public ExecutorService adminOrgVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("admin-org");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Admin] 机构管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 系统配置虚拟线程池
     * - 适用：系统参数配置、字典数据管理、配置项更改
     * - 虚拟线程按需创建
     */
    @Bean("adminSystemConfigVirtualThreadPool")
    public ExecutorService adminSystemConfigVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("admin-system");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Admin] 系统配置虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
